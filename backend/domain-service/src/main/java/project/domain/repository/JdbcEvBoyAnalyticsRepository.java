package project.domain.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import project.domain.model.entity.enums.DayTypeFilter;
import project.domain.model.entity.enums.TimeGranularity;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcEvBoyAnalyticsRepository {

    public record SpotGeoProjection(
            Long spotId,
            String spotName,
            Integer regionCode,
            String serviceProviderName,
            String address,
            double latitude,
            double longitude,
            Double distanceMeters,
            String linkedZoneCode,
            String linkedZoneName,
            int totalChargers
    ) {
    }

    public record SpotPeriodTierRow(
            Long spotId,
            String periodKey,
            String chargerType,
            BigDecimal powerKw,
            long scrapeCount,
            long totalSamples,
            long inUseSamples,
            BigDecimal chargingKwSum
    ) {
    }

    public record HourlyProfileTierRow(
            int localHour,
            String chargerType,
            BigDecimal powerKw,
            long scrapeCount,
            long totalSamples,
            long inUseSamples,
            BigDecimal chargingKwSum
    ) {
    }

    public record ChargerSnapshotRow(
            Long chargerId,
            Instant scrapedAt,
            boolean available,
            boolean inUse,
            boolean fakeAvailableStatus,
            String actualChargingStatus,
            BigDecimal chargingFee,
            String chargingFeeUnit
    ) {
    }

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Autowired
    public JdbcEvBoyAnalyticsRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<SpotGeoProjection> findSpotsWithinRadius(double latitude, double longitude, double radiusMeters) {
        String sql = """
                SELECT
                    s.id AS spot_id,
                    s.name AS spot_name,
                    s.region_code,
                    sp.name AS service_provider_name,
                    s.address,
                    s.latitude,
                    s.longitude,
                    ST_Distance(s.geom, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography) AS distance_meters,
                    NULL::varchar AS linked_zone_code,
                    NULL::varchar AS linked_zone_name,
                    COALESCE(ch.charger_count, 0) AS total_chargers
                FROM ev_boy_spots s
                LEFT JOIN ev_boy_service_providers sp ON sp.id = s.service_provider_id
                LEFT JOIN (
                    SELECT spot_id, COUNT(*) AS charger_count
                    FROM ev_boy_chargers
                    WHERE active = TRUE
                    GROUP BY spot_id
                ) ch ON ch.spot_id = s.id
                WHERE s.active = TRUE
                  AND ST_DWithin(s.geom, ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography, :radiusMeters)
                ORDER BY distance_meters ASC, s.id ASC
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("lat", latitude)
                .addValue("lng", longitude)
                .addValue("radiusMeters", radiusMeters);
        return jdbcTemplate.query(sql, params, (rs, rowNum) -> mapSpotGeoProjection(rs));
    }

    public List<SpotGeoProjection> findSpotsNearHaZones(double radiusMeters, String zoneCode) {
        String zoneClause = zoneCode != null ? "AND z.zone_code = :zoneCode" : "";
        String sql = """
                SELECT DISTINCT ON (s.id)
                    s.id AS spot_id,
                    s.name AS spot_name,
                    s.region_code,
                    sp.name AS service_provider_name,
                    s.address,
                    s.latitude,
                    s.longitude,
                    ST_Distance(s.geom, z.geom) AS distance_meters,
                    z.zone_code AS linked_zone_code,
                    z.name AS linked_zone_name,
                    COALESCE(ch.charger_count, 0) AS total_chargers
                FROM ev_boy_spots s
                JOIN ev_boy_ha_zones z
                  ON z.active = TRUE
                 %s
                 AND ST_DWithin(s.geom, z.geom, :radiusMeters)
                LEFT JOIN ev_boy_service_providers sp ON sp.id = s.service_provider_id
                LEFT JOIN (
                    SELECT spot_id, COUNT(*) AS charger_count
                    FROM ev_boy_chargers
                    WHERE active = TRUE
                    GROUP BY spot_id
                ) ch ON ch.spot_id = s.id
                WHERE s.active = TRUE
                ORDER BY s.id ASC, distance_meters ASC
                """.formatted(zoneClause);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("radiusMeters", radiusMeters);
        if (zoneCode != null) {
            params.addValue("zoneCode", zoneCode);
        }
        return jdbcTemplate.query(sql, params, (rs, rowNum) -> mapSpotGeoProjection(rs));
    }

    public List<SpotPeriodTierRow> findPeriodUsageBySpotIds(
            List<Long> spotIds,
            Instant start,
            Instant end,
            TimeGranularity granularity,
            String timezone
    ) {
        if (spotIds.isEmpty()) {
            return List.of();
        }
        String periodExpr = switch (granularity) {
            case HOUR -> "to_char(h.hour_bucket AT TIME ZONE :timezone, 'YYYYMMDDHH24')";
            case DAY -> "to_char(h.local_date, 'YYYYMMDD')";
            case OVERALL -> "'OVERALL'";
        };

        String groupByPeriod = granularity == TimeGranularity.OVERALL ? "" : "period_key, ";
        String orderByPeriod = granularity == TimeGranularity.OVERALL ? "" : "period_key ASC, ";

        String sql = """
                SELECT
                    h.spot_id,
                    %s AS period_key,
                    h.charger_type,
                    h.power_kw,
                    SUM(h.scrape_count) AS scrape_count,
                    SUM(h.total_charger_samples) AS total_samples,
                    SUM(h.in_use_samples) AS in_use_samples,
                    SUM(h.charging_kw_sum) AS charging_kw_sum
                FROM ev_boy_spot_hourly_stats h
                WHERE h.spot_id IN (:spotIds)
                  AND h.hour_bucket >= date_trunc('hour', CAST(:startTime AS timestamptz))
                  AND h.hour_bucket <= CAST(:endTime AS timestamptz)
                GROUP BY h.spot_id, %sh.charger_type, h.power_kw
                ORDER BY h.spot_id ASC, %sh.power_kw DESC, h.charger_type ASC
                """.formatted(periodExpr, groupByPeriod, orderByPeriod);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("spotIds", spotIds)
                .addValue("startTime", Timestamp.from(start))
                .addValue("endTime", Timestamp.from(end))
                .addValue("timezone", timezone);

        return jdbcTemplate.query(sql, params, (rs, rowNum) -> new SpotPeriodTierRow(
                rs.getLong("spot_id"),
                rs.getString("period_key"),
                rs.getString("charger_type"),
                rs.getBigDecimal("power_kw"),
                rs.getLong("scrape_count"),
                rs.getLong("total_samples"),
                rs.getLong("in_use_samples"),
                rs.getBigDecimal("charging_kw_sum")
        ));
    }

    public List<HourlyProfileTierRow> findSpotHourlyProfile(
            Long spotId,
            Instant start,
            Instant end,
            DayTypeFilter dayFilter
    ) {
        String dayClause = switch (dayFilter) {
            case WEEKDAY -> "AND EXTRACT(ISODOW FROM h.local_date) BETWEEN 1 AND 5";
            case WEEKEND -> "AND EXTRACT(ISODOW FROM h.local_date) IN (6, 7)";
            case ALL -> "";
        };

        String sql = """
                SELECT
                    h.local_hour,
                    h.charger_type,
                    h.power_kw,
                    SUM(h.scrape_count) AS scrape_count,
                    SUM(h.total_charger_samples) AS total_samples,
                    SUM(h.in_use_samples) AS in_use_samples,
                    SUM(h.charging_kw_sum) AS charging_kw_sum
                FROM ev_boy_spot_hourly_stats h
                WHERE h.spot_id = :spotId
                  AND h.hour_bucket >= date_trunc('hour', CAST(:startTime AS timestamptz))
                  AND h.hour_bucket <= CAST(:endTime AS timestamptz)
                  %s
                GROUP BY h.local_hour, h.charger_type, h.power_kw
                ORDER BY h.local_hour ASC, h.power_kw DESC, h.charger_type ASC
                """.formatted(dayClause);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("spotId", spotId)
                .addValue("startTime", Timestamp.from(start))
                .addValue("endTime", Timestamp.from(end));

        return jdbcTemplate.query(sql, params, (rs, rowNum) -> new HourlyProfileTierRow(
                rs.getInt("local_hour"),
                rs.getString("charger_type"),
                rs.getBigDecimal("power_kw"),
                rs.getLong("scrape_count"),
                rs.getLong("total_samples"),
                rs.getLong("in_use_samples"),
                rs.getBigDecimal("charging_kw_sum")
        ));
    }

    public List<ChargerSnapshotRow> findSpotChargerSnapshots(Long spotId, Instant start, Instant end) {
        String sql = """
                SELECT
                    s.charger_id,
                    s.scraped_at,
                    s.is_available,
                    s.is_in_use,
                    s.is_fake_available_status,
                    s.actual_charging_status,
                    s.charging_fee,
                    s.charging_fee_unit
                FROM ev_boy_scrape_charger_snapshots s
                WHERE s.spot_id = :spotId
                  AND s.scraped_at >= CAST(:startTime AS timestamptz)
                  AND s.scraped_at <= CAST(:endTime AS timestamptz)
                ORDER BY s.charger_id ASC, s.scraped_at ASC
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("spotId", spotId)
                .addValue("startTime", Timestamp.from(start))
                .addValue("endTime", Timestamp.from(end));

        return jdbcTemplate.query(sql, params, (rs, rowNum) -> new ChargerSnapshotRow(
                rs.getLong("charger_id"),
                rs.getTimestamp("scraped_at").toInstant(),
                rs.getBoolean("is_available"),
                rs.getBoolean("is_in_use"),
                rs.getBoolean("is_fake_available_status"),
                rs.getString("actual_charging_status"),
                rs.getBigDecimal("charging_fee"),
                rs.getString("charging_fee_unit")
        ));
    }

    private SpotGeoProjection mapSpotGeoProjection(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new SpotGeoProjection(
                rs.getLong("spot_id"),
                rs.getString("spot_name"),
                (Integer) rs.getObject("region_code"),
                rs.getString("service_provider_name"),
                rs.getString("address"),
                rs.getDouble("latitude"),
                rs.getDouble("longitude"),
                (Double) rs.getObject("distance_meters"),
                rs.getString("linked_zone_code"),
                rs.getString("linked_zone_name"),
                rs.getInt("total_chargers")
        );
    }
}
