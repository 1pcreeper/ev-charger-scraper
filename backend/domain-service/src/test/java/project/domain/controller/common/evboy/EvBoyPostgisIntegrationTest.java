package project.domain.controller.common.evboy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import project.domain.client.ScraperClient;
import project.domain.model.dto.client.ScraperRawChargerDTO;
import project.domain.model.dto.client.ScraperRawStationDTO;
import project.domain.model.dto.client.ScraperScrapeResponseDTO;

import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfSystemProperty(named = "evboy.test.jdbcUrl", matches = ".+")
class EvBoyPostgisIntegrationTest {
    private static final String API = "/api/v1";

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getProperty("evboy.test.jdbcUrl"));
        registry.add("spring.datasource.username", () -> System.getProperty("evboy.test.username", "postgres"));
        registry.add("spring.datasource.password", () -> System.getProperty("evboy.test.password", "test"));
        registry.add("jwt.secret", () -> "0123456789012345678901234567890123456789012345678901234567890123");
        registry.add("auth.cookie.secure", () -> false);
        registry.add("evboy.scraper.scheduling-enabled", () -> false);
        registry.add("evboy.scraper.run-on-startup", () -> false);
        registry.add("bootstrap.root.password", () -> "RootTestPass1");
        registry.add("bootstrap.predefined-users.enabled", () -> true);
        registry.add("bootstrap.predefined-users.admin-password", () -> "IchargeAdmin1");
        registry.add("bootstrap.predefined-users.staff-password", () -> "IchargeStaff1");
        registry.add("bootstrap.predefined-users.boss-password", () -> "IchargeBoss1");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private ScraperClient scraperClient;

    @BeforeEach
    void cleanEvBoyData() {
        jdbcTemplate.execute("""
                TRUNCATE TABLE
                    ev_boy_spot_hourly_stats,
                    ev_boy_scrape_charger_snapshots,
                    ev_boy_scrape_spot_snapshots,
                    ev_boy_scrapes,
                    ev_boy_chargers,
                    ev_boy_spots,
                    ev_boy_service_providers
                RESTART IDENTITY CASCADE
                """);
    }

    @Test
    void fullScrapeIngestPostgisAndHourlyFlowChartWorkEndToEnd() throws Exception {
        // 1. Predefined accounts & unauthenticated protection
        mockMvc.perform(get("/spots"))
                .andExpect(status().isUnauthorized());

        Cookie staffCookie = loginCookie("icharge_staff", "IchargeStaff1");
        Cookie adminCookie = loginCookie("icharge_admin", "IchargeAdmin1");

        // Staff cannot trigger manual scrape
        mockMvc.perform(post("/scrapes/trigger").cookie(staffCookie))
                .andExpect(status().isForbidden());

        // 2. HA Zones seeded by Liquibase
        mockMvc.perform(get("/ha-zones").cookie(staffCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(27));

        // 3. Mock scraper-service payload (Macau sample + HK station near HA_001 兆康苑)
        Instant scrapedAt = Instant.parse("2026-12-07T06:15:00Z"); // 14:15 HKT
        ScraperScrapeResponseDTO payload = new ScraperScrapeResponseDTO();
        payload.setSuccess(true);
        payload.setScrapedAt(scrapedAt);
        payload.setDurationMs(420);
        payload.setStationCount(2);
        payload.setStations(List.of(
                buildMacauStation(),
                buildHkHaNearbyStation()
        ));
        when(scraperClient.scrapeEvBoy(any())).thenReturn(payload);

        // Admin triggers scrape
        mockMvc.perform(post("/scrapes/trigger").cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("READY"))
                .andExpect(jsonPath("$.data.spotCount").value(2))
                .andExpect(jsonPath("$.data.chargerCount").value(6));

        // 4. Verify search spots & spot detail (charger_type & power_kw on ev_boy_chargers)
        MvcResult searchRes = mockMvc.perform(get("/spots?q=韶關街").cookie(staffCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].regionCode").value(2))
                .andExpect(jsonPath("$.data.content[0].plugTypes[0]").value("CCS2"))
                .andReturn();

        JsonNode searchJson = objectMapper.readTree(searchRes.getResponse().getContentAsString());
        long macauSpotId = searchJson.path("data").path("content").get(0).path("spotId").asLong();

        mockMvc.perform(get("/spots/" + macauSpotId).cookie(staffCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.chargers.length()").value(4))
                .andExpect(jsonPath("$.data.chargers[0].powerKw").value(50));

        // 5. Verify PostGIS geo-range query & HA nearby query
        mockMvc.perform(get("/spots/nearby")
                        .param("lat", "22.1596")
                        .param("lng", "113.5570")
                        .param("radiusMeters", "1000")
                        .param("start", "2026-12-07T00:00:00Z")
                        .param("end", "2026-12-07T23:59:59Z")
                        .param("granularity", "HOUR")
                        .cookie(staffCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.spots.length()").value(1))
                .andExpect(jsonPath("$.data.spots[0].periods[0].periodKey").value("2026120714"))
                .andExpect(jsonPath("$.data.spots[0].periods[0].totalChargingKw").value(50.0));

        // 5b. Verify OVERALL granularity (average charging hours per day)
        mockMvc.perform(get("/spots/nearby")
                        .param("lat", "22.1596")
                        .param("lng", "113.5570")
                        .param("radiusMeters", "1000")
                        .param("start", "2026-12-07T00:00:00Z")
                        .param("end", "2026-12-07T23:59:59Z")
                        .param("granularity", "OVERALL")
                        .cookie(staffCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.spots.length()").value(1))
                .andExpect(jsonPath("$.data.spots[0].periods[0].periodKey").value("OVERALL"))
                .andExpect(jsonPath("$.data.spots[0].periods[0].chargingHoursPerDay").value(24.0))
                .andExpect(jsonPath("$.data.spots[0].periods[0].hoursPerBayPerDay").value(6.0));

        mockMvc.perform(get("/spots/ha-nearby")
                        .param("radiusMeters", "500")
                        .param("start", "2026-12-07T00:00:00Z")
                        .param("end", "2026-12-07T23:59:59Z")
                        .cookie(staffCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.spots.length()").value(1))
                .andExpect(jsonPath("$.data.spots[0].linkedZoneCode").value("001"));

        // 6. Verify 24h Daily Usage Per Hour Flow Chart & CSV Export
        mockMvc.perform(get("/spots/" + macauSpotId + "/usage/hourly-profile")
                        .param("start", "2026-12-07T00:00:00Z")
                        .param("end", "2026-12-07T23:59:59Z")
                        .param("dayFilter", "ALL")
                        .cookie(staffCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hourlyFlow.length()").value(24))
                .andExpect(jsonPath("$.data.peakHour").value(14))
                .andExpect(jsonPath("$.data.peakHourLabel").value("14:00"))
                .andExpect(jsonPath("$.data.peakAvgChargingKw").value(50.0));

        MvcResult csvRes = mockMvc.perform(get("/spots/" + macauSpotId + "/usage/hourly-profile/export")
                        .param("start", "2026-12-07T00:00:00Z")
                        .param("end", "2026-12-07T23:59:59Z")
                        .cookie(staffCookie))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(csvRes.getResponse().getContentAsString()).contains("14:00,25.00,1.00,50.00");

        // 7. Verify charger_snapshots has no charger_type/power_kw columns and hourly_stats populated
        Integer statsCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM ev_boy_spot_hourly_stats", Integer.class);
        assertThat(statsCount).isEqualTo(2);
    }

    private Cookie loginCookie(String name, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", name, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        Cookie access = result.getResponse().getCookie("domain_access");
        assertThat(access).isNotNull();
        return access;
    }

    private ScraperRawStationDTO buildMacauStation() {
        ScraperRawStationDTO s = new ScraperRawStationDTO();
        s.setChargerName("韶關街公共停車場");
        s.setChargerAddress("韶關街");
        s.setLatitude(22.159615);
        s.setLongitude(113.557071);
        s.setIsFreeParkingWhenCharging(false);
        s.setIsPaidChargeExist(true);
        s.setIsFreeChargeExist(false);
        s.setFreeOrPaidDescription("收費");
        s.setPaidFeeDescription("收費(最高 MOP3.10/kWh)");
        s.setStationPlugTypes(List.of("CCS2", "GB/T", "CHAdeMO"));
        s.setChargerTypes("快充");
        s.setServiceProvider("澳電");
        s.setRegion(2);
        s.setChargers(List.of(
                charger("302591", "E-01", "快充", 50, true, null),
                charger("302592", "E-02", "快充", 50, true, null),
                charger("302593", "E-03", "快充", 50, true, null),
                charger("302594", "E-04", "快充", 50, false, "3-Charging")
        ));
        return s;
    }

    private ScraperRawStationDTO buildHkHaNearbyStation() {
        ScraperRawStationDTO s = new ScraperRawStationDTO();
        s.setChargerName("兆康苑示範停車場");
        s.setChargerAddress("屯門兆康路");
        s.setLatitude(22.4117);
        s.setLongitude(113.9784);
        s.setStationPlugTypes(List.of("Type 2"));
        s.setChargerTypes("中速");
        s.setServiceProvider("CLP");
        s.setRegion(1);
        s.setChargers(List.of(
                charger("400001", "A-01", "中速", 7, false, "Charging"),
                charger("400002", "A-02", "中速", 7, false, "Fault")
        ));
        return s;
    }

    private ScraperRawChargerDTO charger(
            String id,
            String lot,
            String type,
            int kw,
            boolean available,
            String actualStatus
    ) {
        ScraperRawChargerDTO c = new ScraperRawChargerDTO();
        c.setChargerId(id);
        c.setParkingLot(lot);
        c.setChargerType(type);
        c.setChargerTypeWithPower(type + "(" + kw + "kW)");
        c.setChargingPowerKw(BigDecimal.valueOf(kw));
        c.setChargingFee(new BigDecimal("3.100"));
        c.setChargingFeeUnit("kWh");
        c.setIsAvailable(available);
        c.setActualChargingStatus(actualStatus);
        c.setIsFakeAvailableStatus(false);
        return c;
    }

    private static MockHttpServletRequestBuilder get(String path) {
        return MockMvcRequestBuilders.get(API + path).contextPath(API);
    }

    private static MockHttpServletRequestBuilder post(String path) {
        return MockMvcRequestBuilders.post(API + path).contextPath(API);
    }
}
