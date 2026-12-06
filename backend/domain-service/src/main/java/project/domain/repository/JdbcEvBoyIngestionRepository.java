package project.domain.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Array;
import java.sql.Connection;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcEvBoyIngestionRepository {

    public record SpotSnapshotInsertRow(
            long scrapeId,
            long spotId,
            Instant scrapedAt,
            int totalChargers,
            int availableChargers,
            int inUseChargers,
            BigDecimal chargingPowerKwSum,
            Boolean isFreeParkingWhenCharging,
            Boolean isPaidChargeExist,
            Boolean isFreeChargeExist,
            String paidFeeDescription,
            List<String> plugTypes
    ) {
    }

    public record ChargerSnapshotInsertRow(
            long scrapeId,
            long spotId,
            long chargerId,
            Instant scrapedAt,
            boolean isAvailable,
            boolean isInUse,
            boolean isFakeAvailableStatus,
            String actualChargingStatus,
            BigDecimal chargingFee,
            String chargingFeeUnit
    ) {
    }

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Autowired
    public JdbcEvBoyIngestionRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void batchInsertSpotSnapshots(List<SpotSnapshotInsertRow> rows) {
        if (rows.isEmpty()) {
            return;
        }
        String sql = """
                INSERT INTO ev_boy_scrape_spot_snapshots (
                    scrape_id, spot_id, scraped_at, total_chargers, available_chargers,
                    in_use_chargers, charging_power_kw_sum, is_free_parking_when_charging,
                    is_paid_charge_exist, is_free_charge_exist, paid_fee_description, plug_types
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (scrape_id, spot_id) DO NOTHING
                """;
        jdbcTemplate.getJdbcTemplate().batchUpdate(sql, rows, 200, (ps, row) -> {
            ps.setLong(1, row.scrapeId());
            ps.setLong(2, row.spotId());
            ps.setTimestamp(3, Timestamp.from(row.scrapedAt()));
            ps.setInt(4, row.totalChargers());
            ps.setInt(5, row.availableChargers());
            ps.setInt(6, row.inUseChargers());
            ps.setBigDecimal(7, row.chargingPowerKwSum());
            ps.setObject(8, row.isFreeParkingWhenCharging());
            ps.setObject(9, row.isPaidChargeExist());
            ps.setObject(10, row.isFreeChargeExist());
            ps.setString(11, row.paidFeeDescription());
            Connection connection = ps.getConnection();
            Array plugArray = connection.createArrayOf("text", row.plugTypes().toArray(new String[0]));
            ps.setArray(12, plugArray);
        });
    }

    public void batchInsertChargerSnapshots(List<ChargerSnapshotInsertRow> rows) {
        if (rows.isEmpty()) {
            return;
        }
        String sql = """
                INSERT INTO ev_boy_scrape_charger_snapshots (
                    scrape_id, spot_id, charger_id, scraped_at, is_available,
                    is_in_use, is_fake_available_status, actual_charging_status,
                    charging_fee, charging_fee_unit
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (scrape_id, charger_id) DO NOTHING
                """;
        jdbcTemplate.getJdbcTemplate().batchUpdate(sql, rows, 500, (ps, row) -> {
            ps.setLong(1, row.scrapeId());
            ps.setLong(2, row.spotId());
            ps.setLong(3, row.chargerId());
            ps.setTimestamp(4, Timestamp.from(row.scrapedAt()));
            ps.setBoolean(5, row.isAvailable());
            ps.setBoolean(6, row.isInUse());
            ps.setBoolean(7, row.isFakeAvailableStatus());
            ps.setString(8, row.actualChargingStatus());
            ps.setBigDecimal(9, row.chargingFee());
            ps.setString(10, row.chargingFeeUnit());
        });
    }

    public void upsertHourlyStatsForScrape(long scrapeId, String timezone) {
        String sql = """
                WITH scrape_agg AS (
                    SELECT
                        s.spot_id,
                        (date_trunc('hour', s.scraped_at AT TIME ZONE :timezone) AT TIME ZONE :timezone) AS hour_bucket,
                        (s.scraped_at AT TIME ZONE :timezone)::date AS local_date,
                        EXTRACT(HOUR FROM (s.scraped_at AT TIME ZONE :timezone))::smallint AS local_hour,
                        COALESCE(NULLIF(c.charger_type, ''), 'Unknown') AS charger_type,
                        COALESCE(c.power_kw, 0) AS power_kw,
                        COUNT(*) FILTER (WHERE s.is_fake_available_status IS NOT TRUE) AS total_charger_samples,
                        COUNT(*) FILTER (WHERE s.is_fake_available_status IS NOT TRUE AND s.is_in_use IS TRUE) AS in_use_samples,
                        COALESCE(SUM(
                            CASE
                                WHEN s.is_fake_available_status IS NOT TRUE AND s.is_in_use IS TRUE
                                THEN COALESCE(c.power_kw, 0)
                                ELSE 0
                            END
                        ), 0) AS charging_kw_sum
                    FROM ev_boy_scrape_charger_snapshots s
                    JOIN ev_boy_chargers c ON c.id = s.charger_id
                    WHERE s.scrape_id = :scrapeId
                    GROUP BY
                        s.spot_id,
                        hour_bucket,
                        local_date,
                        local_hour,
                        COALESCE(NULLIF(c.charger_type, ''), 'Unknown'),
                        COALESCE(c.power_kw, 0)
                )
                INSERT INTO ev_boy_spot_hourly_stats (
                    spot_id, hour_bucket, local_date, local_hour, charger_type, power_kw,
                    scrape_count, total_charger_samples, in_use_samples, charging_kw_sum
                )
                SELECT
                    spot_id, hour_bucket, local_date, local_hour, charger_type, power_kw,
                    1, total_charger_samples, in_use_samples, charging_kw_sum
                FROM scrape_agg
                WHERE total_charger_samples > 0
                ON CONFLICT (spot_id, hour_bucket, charger_type, power_kw)
                DO UPDATE SET
                    scrape_count = ev_boy_spot_hourly_stats.scrape_count + 1,
                    total_charger_samples = ev_boy_spot_hourly_stats.total_charger_samples + EXCLUDED.total_charger_samples,
                    in_use_samples = ev_boy_spot_hourly_stats.in_use_samples + EXCLUDED.in_use_samples,
                    charging_kw_sum = ev_boy_spot_hourly_stats.charging_kw_sum + EXCLUDED.charging_kw_sum
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("scrapeId", scrapeId)
                .addValue("timezone", timezone);
        jdbcTemplate.update(sql, params);
    }
}
