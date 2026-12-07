package project.domain.service.common;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import project.domain.mapper.EvBoySpotMapper;
import project.domain.mapper.PaginationMapper;
import project.domain.model.dto.base.response.PaginationBaseResponseDTO;
import project.domain.model.dto.objects.ChargerHardwareDTO;
import project.domain.model.dto.objects.ChargerTierUsageDTO;
import project.domain.model.dto.objects.PeriodUsagePointDTO;
import project.domain.model.dto.objects.SpotSummaryDTO;
import project.domain.model.dto.objects.SpotUsageSummaryDTO;
import project.domain.model.dto.response.GeoUsageOverviewResponseDTO;
import project.domain.model.dto.response.SpotDetailResponseDTO;
import project.domain.model.entity.EvBoySpot;
import project.domain.model.entity.enums.TimeGranularity;
import project.domain.properties.EvBoyProperties;
import project.domain.repository.JdbcEvBoyAnalyticsRepository;
import project.domain.repository.JdbcEvBoyAnalyticsRepository.SpotGeoProjection;
import project.domain.repository.JdbcEvBoyAnalyticsRepository.SpotPeriodTierRow;
import project.domain.service.checker.EvBoyQueryCheckerService;
import project.domain.service.manager.EvBoyChargerManagerService;
import project.domain.service.manager.EvBoySpotManagerService;
import project.domain.util.EvBoyChargingStatusEvaluator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class EvBoySpotService {
    private final EvBoySpotManagerService spotManagerService;
    private final EvBoyChargerManagerService chargerManagerService;
    private final JdbcEvBoyAnalyticsRepository analyticsRepository;
    private final EvBoyQueryCheckerService queryCheckerService;
    private final EvBoySpotMapper spotMapper;
    private final PaginationMapper paginationMapper;
    private final EvBoyProperties evBoyProperties;

    @Autowired
    public EvBoySpotService(
            EvBoySpotManagerService spotManagerService,
            EvBoyChargerManagerService chargerManagerService,
            JdbcEvBoyAnalyticsRepository analyticsRepository,
            EvBoyQueryCheckerService queryCheckerService,
            EvBoySpotMapper spotMapper,
            PaginationMapper paginationMapper,
            EvBoyProperties evBoyProperties
    ) {
        this.spotManagerService = spotManagerService;
        this.chargerManagerService = chargerManagerService;
        this.analyticsRepository = analyticsRepository;
        this.queryCheckerService = queryCheckerService;
        this.spotMapper = spotMapper;
        this.paginationMapper = paginationMapper;
        this.evBoyProperties = evBoyProperties;
    }

    @Transactional(readOnly = true)
    public PaginationBaseResponseDTO<SpotSummaryDTO> searchSpots(
            String query,
            Integer regionCode,
            Long providerId,
            boolean activeOnly,
            Pageable pageable
    ) {
        Page<EvBoySpot> page = spotManagerService.search(query, regionCode, providerId, activeOnly, pageable);
        return paginationMapper.toDTO(page, spotMapper::toSpotSummaryDTO);
    }

    @Transactional(readOnly = true)
    public SpotDetailResponseDTO findSpotDetail(Long spotId) {
        EvBoySpot spot = spotManagerService.findWithProviderById(spotId);
        List<ChargerHardwareDTO> chargers = chargerManagerService.findBySpotId(spotId).stream()
                .map(spotMapper::toChargerHardwareDTO)
                .toList();
        return SpotDetailResponseDTO.builder()
                .spot(spotMapper.toSpotSummaryDTO(spot))
                .chargers(chargers)
                .build();
    }

    @Transactional(readOnly = true)
    public GeoUsageOverviewResponseDTO findNearbySpotsUsage(
            double latitude,
            double longitude,
            double radiusMeters,
            Instant start,
            Instant end,
            TimeGranularity granularity
    ) {
        queryCheckerService.checkCoordinatesAndRadius(latitude, longitude, radiusMeters);
        queryCheckerService.checkTimeRange(start, end);

        List<SpotGeoProjection> projections = analyticsRepository.findSpotsWithinRadius(
                latitude, longitude, radiusMeters);
        List<SpotUsageSummaryDTO> spots = assembleSpotUsageSummaries(projections, start, end, granularity);

        return GeoUsageOverviewResponseDTO.builder()
                .searchLat(latitude)
                .searchLng(longitude)
                .radiusMeters(radiusMeters)
                .start(start)
                .end(end)
                .granularity(granularity)
                .timezone(evBoyProperties.getTimezone())
                .spots(spots)
                .build();
    }

    @Transactional(readOnly = true)
    public GeoUsageOverviewResponseDTO findHaNearbySpotsUsage(
            double radiusMeters,
            String zoneCode,
            Instant start,
            Instant end,
            TimeGranularity granularity
    ) {
        queryCheckerService.checkRadius(radiusMeters);
        queryCheckerService.checkTimeRange(start, end);

        String normalizedZoneCode = (zoneCode == null || zoneCode.isBlank()) ? null : zoneCode.trim();
        List<SpotGeoProjection> projections = analyticsRepository.findSpotsNearHaZones(
                radiusMeters, normalizedZoneCode);
        List<SpotUsageSummaryDTO> spots = assembleSpotUsageSummaries(projections, start, end, granularity);

        return GeoUsageOverviewResponseDTO.builder()
                .radiusMeters(radiusMeters)
                .start(start)
                .end(end)
                .granularity(granularity)
                .timezone(evBoyProperties.getTimezone())
                .spots(spots)
                .build();
    }

    public List<SpotUsageSummaryDTO> assembleSpotUsageSummaries(
            List<SpotGeoProjection> projections,
            Instant start,
            Instant end,
            TimeGranularity granularity
    ) {
        if (projections.isEmpty()) {
            return List.of();
        }
        List<Long> spotIds = projections.stream().map(SpotGeoProjection::spotId).toList();
        List<SpotPeriodTierRow> rows = analyticsRepository.findPeriodUsageBySpotIds(
                spotIds, start, end, granularity, evBoyProperties.getTimezone());

        Map<Long, Map<String, List<SpotPeriodTierRow>>> grouped = new LinkedHashMap<>();
        for (SpotPeriodTierRow row : rows) {
            grouped.computeIfAbsent(row.spotId(), ignored -> new LinkedHashMap<>())
                    .computeIfAbsent(row.periodKey(), ignored -> new ArrayList<>())
                    .add(row);
        }

        List<SpotUsageSummaryDTO> result = new ArrayList<>(projections.size());
        for (SpotGeoProjection p : projections) {
            Map<String, List<SpotPeriodTierRow>> spotPeriods = grouped.getOrDefault(p.spotId(), Map.of());
            List<PeriodUsagePointDTO> periodDtos = spotPeriods.entrySet().stream()
                    .map(entry -> toPeriodUsagePointDTO(entry.getKey(), entry.getValue()))
                    .toList();

            result.add(SpotUsageSummaryDTO.builder()
                    .spotId(p.spotId())
                    .spotName(p.spotName())
                    .regionCode(p.regionCode())
                    .serviceProviderName(p.serviceProviderName())
                    .address(p.address())
                    .latitude(p.latitude())
                    .longitude(p.longitude())
                    .distanceMeters(p.distanceMeters() != null ? round(p.distanceMeters(), 1) : null)
                    .linkedZoneCode(p.linkedZoneCode())
                    .linkedZoneName(p.linkedZoneName())
                    .totalChargers(p.totalChargers())
                    .periods(periodDtos)
                    .build());
        }
        return result;
    }

    public static PeriodUsagePointDTO toPeriodUsagePointDTO(String periodKey, List<SpotPeriodTierRow> rows) {
        List<ChargerTierUsageDTO> tiers = new ArrayList<>(rows.size());
        long totalSamples = 0;
        long totalInUseSamples = 0;
        double totalAvgInUse = 0.0;
        double totalChargingKw = 0.0;

        for (SpotPeriodTierRow r : rows) {
            double scrapeCount = Math.max(1L, r.scrapeCount());
            double usageRate = r.totalSamples() > 0 ? (double) r.inUseSamples() / r.totalSamples() : 0.0;
            double avgInUse = r.inUseSamples() / scrapeCount;
            double avgKw = r.chargingKwSum() != null
                    ? r.chargingKwSum().doubleValue() / scrapeCount
                    : 0.0;

            totalSamples += r.totalSamples();
            totalInUseSamples += r.inUseSamples();
            totalAvgInUse += avgInUse;
            totalChargingKw += avgKw;

            tiers.add(ChargerTierUsageDTO.builder()
                    .tierLabel(EvBoyChargingStatusEvaluator.formatTierLabel(r.chargerType(), r.powerKw()))
                    .chargerType(r.chargerType())
                    .powerKw(r.powerKw())
                    .avgUsageRate(round(usageRate, 4))
                    .avgInUse(round(avgInUse, 2))
                    .avgChargingKw(round(avgKw, 2))
                    .chargingHoursPerDay(round(avgInUse * 24.0, 2))
                    .hoursPerBayPerDay(round(usageRate * 24.0, 2))
                    .totalSamples(r.totalSamples())
                    .inUseSamples(r.inUseSamples())
                    .build());
        }

        double overallRate = totalSamples > 0 ? (double) totalInUseSamples / totalSamples : 0.0;
        return PeriodUsagePointDTO.builder()
                .periodKey(periodKey)
                .avgUsageRate(round(overallRate, 4))
                .avgInUse(round(totalAvgInUse, 2))
                .totalChargingKw(round(totalChargingKw, 2))
                .chargingHoursPerDay(round(totalAvgInUse * 24.0, 2))
                .hoursPerBayPerDay(round(overallRate * 24.0, 2))
                .chargerTiers(tiers)
                .build();
    }

    private static double round(double value, int scale) {
        return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP).doubleValue();
    }
}
