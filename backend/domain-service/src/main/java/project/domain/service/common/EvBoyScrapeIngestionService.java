package project.domain.service.common;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import project.domain.model.dto.client.ScraperRawChargerDTO;
import project.domain.model.dto.client.ScraperRawStationDTO;
import project.domain.model.entity.EvBoyCharger;
import project.domain.model.entity.EvBoyScrape;
import project.domain.model.entity.EvBoyServiceProvider;
import project.domain.model.entity.EvBoySpot;
import project.domain.model.entity.enums.ScrapeStatus;
import project.domain.model.entity.enums.ScrapeTriggerSource;
import project.domain.properties.EvBoyProperties;
import project.domain.repository.JdbcEvBoyIngestionRepository;
import project.domain.repository.JdbcEvBoyIngestionRepository.ChargerSnapshotInsertRow;
import project.domain.repository.JdbcEvBoyIngestionRepository.SpotSnapshotInsertRow;
import project.domain.service.manager.EvBoyChargerManagerService;
import project.domain.service.manager.EvBoyScrapeManagerService;
import project.domain.service.manager.EvBoyServiceProviderManagerService;
import project.domain.service.manager.EvBoySpotManagerService;
import project.domain.util.EvBoyChargingStatusEvaluator;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class EvBoyScrapeIngestionService {
    private final EvBoyScrapeManagerService scrapeManagerService;
    private final EvBoyServiceProviderManagerService providerManagerService;
    private final EvBoySpotManagerService spotManagerService;
    private final EvBoyChargerManagerService chargerManagerService;
    private final JdbcEvBoyIngestionRepository ingestionRepository;
    private final EvBoyProperties evBoyProperties;
    private final Clock clock;

    @Autowired
    public EvBoyScrapeIngestionService(
            EvBoyScrapeManagerService scrapeManagerService,
            EvBoyServiceProviderManagerService providerManagerService,
            EvBoySpotManagerService spotManagerService,
            EvBoyChargerManagerService chargerManagerService,
            JdbcEvBoyIngestionRepository ingestionRepository,
            EvBoyProperties evBoyProperties,
            Clock clock
    ) {
        this.scrapeManagerService = scrapeManagerService;
        this.providerManagerService = providerManagerService;
        this.spotManagerService = spotManagerService;
        this.chargerManagerService = chargerManagerService;
        this.ingestionRepository = ingestionRepository;
        this.evBoyProperties = evBoyProperties;
        this.clock = clock;
    }

    @Transactional
    public EvBoyScrape startScrapeRun(ScrapeTriggerSource source, Long actorUserId) {
        EvBoyScrape scrape = EvBoyScrape.builder()
                .scrapedAt(Instant.now(clock))
                .status(ScrapeStatus.RUNNING)
                .triggerSource(source)
                .triggeredByUserId(actorUserId)
                .build();
        return scrapeManagerService.saveAndFlush(scrape);
    }

    @Transactional
    public EvBoyScrape ingestAndComplete(
            Long scrapeId,
            Instant scrapedAt,
            List<ScraperRawStationDTO> stations,
            long startedNanos
    ) {
        EvBoyScrape scrape = scrapeManagerService.findById(scrapeId);
        Instant effectiveScrapedAt = scrapedAt != null ? scrapedAt : scrape.getScrapedAt();
        scrape.setScrapedAt(effectiveScrapedAt);

        Map<String, EvBoyServiceProvider> providerCache = new HashMap<>();
        for (EvBoyServiceProvider p : providerManagerService.findAll()) {
            providerCache.put(p.getCode(), p);
        }

        Map<String, EvBoySpot> spotCache = new HashMap<>();
        for (EvBoySpot s : spotManagerService.findAll()) {
            spotCache.put(s.getSpotKey(), s);
        }

        Map<String, EvBoyCharger> chargerCache = new HashMap<>();
        for (EvBoyCharger c : chargerManagerService.findAll()) {
            chargerCache.put(c.getChargerKey(), c);
        }

        List<EvBoySpot> dirtySpots = new ArrayList<>();
        List<EvBoyCharger> dirtyChargers = new ArrayList<>();
        Map<String, EvBoySpot> newSpotsPendingSave = new HashMap<>();

        // Phase 1: upsert providers and spots
        List<StationResolved> resolvedStations = new ArrayList<>(stations.size());
        for (ScraperRawStationDTO raw : stations) {
            if (raw.getLatitude() == null || raw.getLongitude() == null) {
                continue;
            }
            EvBoyServiceProvider provider = resolveProvider(raw.getServiceProvider(), providerCache);
            String spotKey = EvBoyChargingStatusEvaluator.buildSpotKey(
                    raw.getChargerName(), raw.getLatitude(), raw.getLongitude());
            EvBoySpot spot = spotCache.get(spotKey);
            if (spot == null) {
                spot = EvBoySpot.builder()
                        .spotKey(spotKey)
                        .firstSeenAt(effectiveScrapedAt)
                        .build();
                spotCache.put(spotKey, spot);
                newSpotsPendingSave.put(spotKey, spot);
            }
            applyStationFields(spot, raw, provider, effectiveScrapedAt);
            dirtySpots.add(spot);
            resolvedStations.add(new StationResolved(raw, spot));
        }
        if (!dirtySpots.isEmpty()) {
            spotManagerService.saveAll(dirtySpots);
        }

        // Phase 2: upsert chargers and prepare batch snapshot rows
        List<SpotSnapshotInsertRow> spotSnapshots = new ArrayList<>(resolvedStations.size());
        List<ChargerSnapshotInsertRow> chargerSnapshots = new ArrayList<>();

        for (StationResolved sr : resolvedStations) {
            ScraperRawStationDTO raw = sr.raw();
            EvBoySpot spot = sr.spot();
            List<ScraperRawChargerDTO> rawChargers = raw.getChargers() != null ? raw.getChargers() : List.of();

            int totalChargers = 0;
            int availableChargers = 0;
            int inUseChargers = 0;
            BigDecimal chargingPowerSum = BigDecimal.ZERO;

            for (ScraperRawChargerDTO rc : rawChargers) {
                String chargerKey = EvBoyChargingStatusEvaluator.buildChargerKey(
                        spot.getId(), rc.getChargerId(), rc.getParkingLot());
                EvBoyCharger charger = chargerCache.get(chargerKey);
                if (charger == null) {
                    charger = EvBoyCharger.builder()
                            .spot(spot)
                            .chargerKey(chargerKey)
                            .firstSeenAt(effectiveScrapedAt)
                            .build();
                    chargerCache.put(chargerKey, charger);
                } else {
                    charger.setSpot(spot);
                }
                applyChargerFields(charger, rc, effectiveScrapedAt);
                dirtyChargers.add(charger);
            }
        }
        if (!dirtyChargers.isEmpty()) {
            chargerManagerService.saveAll(dirtyChargers);
        }

        // Phase 3: build batch snapshot rows using persisted charger IDs
        for (StationResolved sr : resolvedStations) {
            ScraperRawStationDTO raw = sr.raw();
            EvBoySpot spot = sr.spot();
            List<ScraperRawChargerDTO> rawChargers = raw.getChargers() != null ? raw.getChargers() : List.of();

            int totalChargers = 0;
            int availableChargers = 0;
            int inUseChargers = 0;
            BigDecimal chargingPowerSum = BigDecimal.ZERO;

            for (ScraperRawChargerDTO rc : rawChargers) {
                String chargerKey = EvBoyChargingStatusEvaluator.buildChargerKey(
                        spot.getId(), rc.getChargerId(), rc.getParkingLot());
                EvBoyCharger charger = chargerCache.get(chargerKey);
                boolean available = Boolean.TRUE.equals(rc.getIsAvailable());
                boolean fakeAvailable = Boolean.TRUE.equals(rc.getIsFakeAvailableStatus());
                boolean inUse = EvBoyChargingStatusEvaluator.evaluateInUse(
                        rc.getIsAvailable(), rc.getIsFakeAvailableStatus(), rc.getActualChargingStatus());

                if (!fakeAvailable) {
                    totalChargers++;
                    if (available && !inUse) {
                        availableChargers++;
                    }
                    if (inUse) {
                        inUseChargers++;
                        if (charger.getPowerKw() != null) {
                            chargingPowerSum = chargingPowerSum.add(charger.getPowerKw());
                        }
                    }
                }

                chargerSnapshots.add(new ChargerSnapshotInsertRow(
                        scrape.getId(),
                        spot.getId(),
                        charger.getId(),
                        effectiveScrapedAt,
                        available,
                        inUse,
                        fakeAvailable,
                        truncate(rc.getActualChargingStatus(), 100),
                        rc.getChargingFee(),
                        truncate(rc.getChargingFeeUnit(), 64)
                ));
            }

            List<String> plugTypes = raw.getStationPlugTypes() != null ? raw.getStationPlugTypes() : List.of();
            spotSnapshots.add(new SpotSnapshotInsertRow(
                    scrape.getId(),
                    spot.getId(),
                    effectiveScrapedAt,
                    totalChargers,
                    availableChargers,
                    inUseChargers,
                    chargingPowerSum,
                    raw.getIsFreeParkingWhenCharging(),
                    raw.getIsPaidChargeExist(),
                    raw.getIsFreeChargeExist(),
                    truncate(raw.getPaidFeeDescription(), 255),
                    plugTypes
            ));
        }

        ingestionRepository.batchInsertSpotSnapshots(spotSnapshots);
        ingestionRepository.batchInsertChargerSnapshots(chargerSnapshots);
        ingestionRepository.upsertHourlyStatsForScrape(scrape.getId(), evBoyProperties.getTimezone());

        Instant completedAt = Instant.now(clock);
        scrape.setCompletedAt(completedAt);
        scrape.setStatus(ScrapeStatus.READY);
        scrape.setSpotCount(spotSnapshots.size());
        scrape.setChargerCount(chargerSnapshots.size());
        scrape.setDurationMs((int) ((System.nanoTime() - startedNanos) / 1_000_000L));
        scrape.setErrorMessage(null);
        return scrapeManagerService.save(scrape);
    }

    @Transactional
    public EvBoyScrape markFailed(Long scrapeId, String errorMessage, long startedNanos) {
        EvBoyScrape scrape = scrapeManagerService.findById(scrapeId);
        scrape.setCompletedAt(Instant.now(clock));
        scrape.setStatus(ScrapeStatus.FAILED);
        scrape.setDurationMs((int) ((System.nanoTime() - startedNanos) / 1_000_000L));
        scrape.setErrorMessage(truncate(errorMessage, 500));
        return scrapeManagerService.save(scrape);
    }

    private EvBoyServiceProvider resolveProvider(
            String rawProvider,
            Map<String, EvBoyServiceProvider> providerCache
    ) {
        String code = (rawProvider == null || rawProvider.isBlank()) ? "UNKNOWN" : rawProvider.trim();
        EvBoyServiceProvider existing = providerCache.get(code);
        if (existing != null) {
            return existing;
        }
        EvBoyServiceProvider created = providerManagerService.save(EvBoyServiceProvider.builder()
                .code(code)
                .name(code)
                .active(true)
                .build());
        providerCache.put(code, created);
        return created;
    }

    private void applyStationFields(
            EvBoySpot spot,
            ScraperRawStationDTO raw,
            EvBoyServiceProvider provider,
            Instant seenAt
    ) {
        spot.setName(raw.getChargerName() != null ? raw.getChargerName().trim() : "UNKNOWN");
        spot.setRegionCode(raw.getRegion());
        spot.setServiceProvider(provider);
        spot.setLatitude(raw.getLatitude());
        spot.setLongitude(raw.getLongitude());
        spot.setAddress(raw.getChargerAddress());
        spot.setParkingInstructions(raw.getParkingInstructions());
        spot.setAddressWithParkingInstructions(raw.getChargerAddressWithParkingInstructions());
        spot.setPlugTypes(raw.getStationPlugTypes() != null ? List.copyOf(raw.getStationPlugTypes()) : List.of());
        spot.setChargerTypesSummary(truncate(raw.getChargerTypes(), 100));
        spot.setIsFreeParkingWhenCharging(raw.getIsFreeParkingWhenCharging());
        spot.setIsPaidChargeExist(raw.getIsPaidChargeExist());
        spot.setIsFreeChargeExist(raw.getIsFreeChargeExist());
        spot.setFreeOrPaidDescription(truncate(raw.getFreeOrPaidDescription(), 100));
        spot.setPaidFeeDescription(truncate(raw.getPaidFeeDescription(), 255));
        spot.setLastSeenAt(seenAt);
        spot.setActive(true);
    }

    private void applyChargerFields(EvBoyCharger charger, ScraperRawChargerDTO rc, Instant seenAt) {
        charger.setExternalChargerId(truncate(rc.getChargerId(), 64));
        charger.setParkingLot(truncate(rc.getParkingLot(), 100));
        charger.setChargerType(truncate(rc.getChargerType(), 64));
        charger.setChargerTypeWithPower(truncate(rc.getChargerTypeWithPower(), 100));
        charger.setPowerKw(rc.getChargingPowerKw());
        charger.setChargingFee(rc.getChargingFee());
        charger.setChargingFeeUnit(truncate(rc.getChargingFeeUnit(), 64));
        charger.setLastSeenAt(seenAt);
        charger.setActive(true);
    }

    private static String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen);
    }

    private record StationResolved(ScraperRawStationDTO raw, EvBoySpot spot) {
    }
}
