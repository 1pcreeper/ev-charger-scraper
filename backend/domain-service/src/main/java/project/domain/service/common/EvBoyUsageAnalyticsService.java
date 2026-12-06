package project.domain.service.common;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import project.domain.mapper.EvBoySpotMapper;
import project.domain.model.dto.objects.ChargerHardwareDTO;
import project.domain.model.dto.objects.ChargerHistoryDTO;
import project.domain.model.dto.objects.ChargerSnapshotPointDTO;
import project.domain.model.dto.objects.ChargerTierUsageDTO;
import project.domain.model.dto.objects.HourlyFlowBucketDTO;
import project.domain.model.dto.objects.PeriodUsagePointDTO;
import project.domain.model.dto.response.SpotChargersHistoryResponseDTO;
import project.domain.model.dto.response.SpotHourlyProfileResponseDTO;
import project.domain.model.dto.response.SpotUsageTimelineResponseDTO;
import project.domain.model.entity.EvBoyCharger;
import project.domain.model.entity.EvBoySpot;
import project.domain.model.entity.enums.DayTypeFilter;
import project.domain.model.entity.enums.TimeGranularity;
import project.domain.properties.EvBoyProperties;
import project.domain.repository.JdbcEvBoyAnalyticsRepository;
import project.domain.repository.JdbcEvBoyAnalyticsRepository.ChargerSnapshotRow;
import project.domain.repository.JdbcEvBoyAnalyticsRepository.HourlyProfileTierRow;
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
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class EvBoyUsageAnalyticsService {
    private final EvBoySpotManagerService spotManagerService;
    private final EvBoyChargerManagerService chargerManagerService;
    private final JdbcEvBoyAnalyticsRepository analyticsRepository;
    private final EvBoyQueryCheckerService queryCheckerService;
    private final EvBoySpotMapper spotMapper;
    private final EvBoyProperties evBoyProperties;

    @Autowired
    public EvBoyUsageAnalyticsService(
            EvBoySpotManagerService spotManagerService,
            EvBoyChargerManagerService chargerManagerService,
            JdbcEvBoyAnalyticsRepository analyticsRepository,
            EvBoyQueryCheckerService queryCheckerService,
            EvBoySpotMapper spotMapper,
            EvBoyProperties evBoyProperties
    ) {
        this.spotManagerService = spotManagerService;
        this.chargerManagerService = chargerManagerService;
        this.analyticsRepository = analyticsRepository;
        this.queryCheckerService = queryCheckerService;
        this.spotMapper = spotMapper;
        this.evBoyProperties = evBoyProperties;
    }

    @Transactional(readOnly = true)
    public SpotUsageTimelineResponseDTO getSpotTimeline(
            Long spotId,
            Instant start,
            Instant end,
            TimeGranularity granularity
    ) {
        queryCheckerService.checkTimeRange(start, end);
        EvBoySpot spot = spotManagerService.findById(spotId);

        List<SpotPeriodTierRow> rows = analyticsRepository.findPeriodUsageBySpotIds(
                List.of(spotId), start, end, granularity, evBoyProperties.getTimezone());

        Map<String, List<SpotPeriodTierRow>> byPeriod = new LinkedHashMap<>();
        for (SpotPeriodTierRow row : rows) {
            byPeriod.computeIfAbsent(row.periodKey(), ignored -> new ArrayList<>()).add(row);
        }

        List<PeriodUsagePointDTO> periods = byPeriod.entrySet().stream()
                .map(entry -> EvBoySpotService.toPeriodUsagePointDTO(entry.getKey(), entry.getValue()))
                .toList();

        return SpotUsageTimelineResponseDTO.builder()
                .spotId(spot.getId())
                .spotName(spot.getName())
                .start(start)
                .end(end)
                .granularity(granularity)
                .timezone(evBoyProperties.getTimezone())
                .periods(periods)
                .build();
    }

    @Transactional(readOnly = true)
    public SpotHourlyProfileResponseDTO getSpotHourlyProfile(
            Long spotId,
            Instant start,
            Instant end,
            DayTypeFilter dayFilter
    ) {
        queryCheckerService.checkTimeRange(start, end);
        EvBoySpot spot = spotManagerService.findById(spotId);
        DayTypeFilter resolvedFilter = dayFilter != null ? dayFilter : DayTypeFilter.ALL;

        List<HourlyProfileTierRow> rows = analyticsRepository.findSpotHourlyProfile(
                spotId, start, end, resolvedFilter);

        Map<Integer, List<HourlyProfileTierRow>> byHour = new LinkedHashMap<>();
        for (HourlyProfileTierRow row : rows) {
            byHour.computeIfAbsent(row.localHour(), ignored -> new ArrayList<>()).add(row);
        }

        List<HourlyFlowBucketDTO> buckets = new ArrayList<>(24);
        Integer peakHour = null;
        String peakHourLabel = null;
        double peakKw = -1.0;
        double peakInUse = 0.0;

        for (int hour = 0; hour < 24; hour++) {
            String hourLabel = String.format(Locale.ROOT, "%02d:00", hour);
            List<HourlyProfileTierRow> hourRows = byHour.getOrDefault(hour, List.of());

            List<ChargerTierUsageDTO> tiers = new ArrayList<>(hourRows.size());
            long totalSamples = 0;
            long totalInUseSamples = 0;
            long maxScrapeCount = 0;
            double totalAvgInUse = 0.0;
            double totalAvgKw = 0.0;

            for (HourlyProfileTierRow r : hourRows) {
                double scrapeCount = Math.max(1L, r.scrapeCount());
                maxScrapeCount = Math.max(maxScrapeCount, r.scrapeCount());
                double usageRate = r.totalSamples() > 0 ? (double) r.inUseSamples() / r.totalSamples() : 0.0;
                double avgInUse = r.inUseSamples() / scrapeCount;
                double avgKw = r.chargingKwSum() != null
                        ? r.chargingKwSum().doubleValue() / scrapeCount
                        : 0.0;

                totalSamples += r.totalSamples();
                totalInUseSamples += r.inUseSamples();
                totalAvgInUse += avgInUse;
                totalAvgKw += avgKw;

                tiers.add(ChargerTierUsageDTO.builder()
                        .tierLabel(EvBoyChargingStatusEvaluator.formatTierLabel(r.chargerType(), r.powerKw()))
                        .chargerType(r.chargerType())
                        .powerKw(r.powerKw())
                        .avgUsageRate(round(usageRate, 4))
                        .avgInUse(round(avgInUse, 2))
                        .avgChargingKw(round(avgKw, 2))
                        .totalSamples(r.totalSamples())
                        .inUseSamples(r.inUseSamples())
                        .build());
            }

            double overallRate = totalSamples > 0 ? (double) totalInUseSamples / totalSamples : 0.0;
            double roundedKw = round(totalAvgKw, 2);
            double roundedInUse = round(totalAvgInUse, 2);

            if (maxScrapeCount > 0 && roundedKw > peakKw) {
                peakKw = roundedKw;
                peakInUse = roundedInUse;
                peakHour = hour;
                peakHourLabel = hourLabel;
            }

            buckets.add(HourlyFlowBucketDTO.builder()
                    .hour(hour)
                    .hourLabel(hourLabel)
                    .avgUsageRate(round(overallRate, 4))
                    .avgInUse(roundedInUse)
                    .avgChargingKw(roundedKw)
                    .sampleScrapes(maxScrapeCount)
                    .tiers(tiers)
                    .build());
        }

        return SpotHourlyProfileResponseDTO.builder()
                .spotId(spot.getId())
                .spotName(spot.getName())
                .start(start)
                .end(end)
                .dayFilter(resolvedFilter)
                .timezone(evBoyProperties.getTimezone())
                .peakHour(peakHour)
                .peakHourLabel(peakHourLabel)
                .peakAvgChargingKw(peakKw >= 0 ? peakKw : 0.0)
                .peakAvgInUse(peakInUse)
                .hourlyFlow(buckets)
                .build();
    }

    @Transactional(readOnly = true)
    public String exportSpotHourlyProfileCsv(
            Long spotId,
            Instant start,
            Instant end,
            DayTypeFilter dayFilter
    ) {
        SpotHourlyProfileResponseDTO profile = getSpotHourlyProfile(spotId, start, end, dayFilter);
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("SpotID,SpotName,Hour,AvgUtilizationPct,AvgChargersInUse,AvgChargingKw,SampleScrapes,TierBreakdown\n");
        for (HourlyFlowBucketDTO bucket : profile.getHourlyFlow()) {
            String tierSummary = bucket.getTiers().stream()
                    .map(t -> String.format(
                            Locale.ROOT,
                            "%s: %.1f kW (%.2f in use, %.1f%%)",
                            t.getTierLabel(),
                            t.getAvgChargingKw(),
                            t.getAvgInUse(),
                            t.getAvgUsageRate() * 100.0
                    ))
                    .collect(Collectors.joining(" | "));
            sb.append(profile.getSpotId()).append(',')
                    .append(escapeCsv(profile.getSpotName())).append(',')
                    .append(bucket.getHourLabel()).append(',')
                    .append(String.format(Locale.ROOT, "%.2f", bucket.getAvgUsageRate() * 100.0)).append(',')
                    .append(String.format(Locale.ROOT, "%.2f", bucket.getAvgInUse())).append(',')
                    .append(String.format(Locale.ROOT, "%.2f", bucket.getAvgChargingKw())).append(',')
                    .append(bucket.getSampleScrapes()).append(',')
                    .append(escapeCsv(tierSummary)).append('\n');
        }
        return sb.toString();
    }

    @Transactional(readOnly = true)
    public SpotChargersHistoryResponseDTO getSpotChargersHistory(Long spotId, Instant start, Instant end) {
        queryCheckerService.checkBoundedSnapshotRange(start, end);
        queryCheckerService.checkSpotExists(spotId);

        List<EvBoyCharger> chargers = chargerManagerService.findBySpotId(spotId);
        List<ChargerSnapshotRow> snapshotRows = analyticsRepository.findSpotChargerSnapshots(spotId, start, end);

        Map<Long, List<ChargerSnapshotPointDTO>> snapsByCharger = new LinkedHashMap<>();
        for (ChargerSnapshotRow row : snapshotRows) {
            snapsByCharger.computeIfAbsent(row.chargerId(), ignored -> new ArrayList<>())
                    .add(ChargerSnapshotPointDTO.builder()
                            .scrapedAt(row.scrapedAt())
                            .available(row.available())
                            .inUse(row.inUse())
                            .fakeAvailableStatus(row.fakeAvailableStatus())
                            .actualChargingStatus(row.actualChargingStatus())
                            .chargingFee(row.chargingFee())
                            .chargingFeeUnit(row.chargingFeeUnit())
                            .build());
        }

        List<ChargerHistoryDTO> chargerHistories = chargers.stream()
                .map(charger -> {
                    ChargerHardwareDTO hw = spotMapper.toChargerHardwareDTO(charger);
                    return ChargerHistoryDTO.builder()
                            .charger(hw)
                            .snapshots(snapsByCharger.getOrDefault(charger.getId(), List.of()))
                            .build();
                })
                .toList();

        return SpotChargersHistoryResponseDTO.builder()
                .spotId(spotId)
                .start(start)
                .end(end)
                .chargers(chargerHistories)
                .build();
    }

    private static double round(double value, int scale) {
        return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP).doubleValue();
    }

    private static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
