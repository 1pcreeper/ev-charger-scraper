package project.domain.util;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Set;

public final class EvBoyChargingStatusEvaluator {

    private static final Set<String> ACTIVE_CHARGING_STATUSES = Set.of(
            "3-charging",
            "6-finishing",
            "9-charging",
            "1-charging",
            "3-finishing",
            "1-finishing",
            "charging",
            "finishing",
            "已完成",
            "充電",
            "接槍",
            "充电中",
            "已插枪"
    );

    private EvBoyChargingStatusEvaluator() {
    }

    public static boolean evaluateInUse(
            Boolean isAvailable,
            Boolean isFakeAvailableStatus,
            String actualChargingStatus
    ) {
        if (Boolean.TRUE.equals(isFakeAvailableStatus)) {
            return false;
        }
        if (actualChargingStatus != null && !actualChargingStatus.isBlank()) {
            String normalized = actualChargingStatus.trim().toLowerCase(Locale.ROOT);
            if (ACTIVE_CHARGING_STATUSES.contains(normalized)) {
                return true;
            }
            return normalized.contains("charging") || normalized.contains("finishing");
        }
        return Boolean.FALSE.equals(isAvailable);
    }

    public static String buildSpotKey(String chargerName, double latitude, double longitude) {
        String safeName = chargerName == null ? "UNKNOWN" : chargerName.trim();
        return String.format(Locale.ROOT, "%s::%.6f,%.6f", safeName, latitude, longitude);
    }

    public static String buildChargerKey(long spotId, String externalChargerId, String parkingLot) {
        if (externalChargerId != null && !externalChargerId.isBlank()) {
            return "ID:" + externalChargerId.trim();
        }
        String safeLot = (parkingLot == null || parkingLot.isBlank()) ? "UNKNOWN" : parkingLot.trim();
        return "LOT:" + spotId + ":" + safeLot;
    }

    public static String formatTierLabel(String chargerType, BigDecimal powerKw) {
        String safeType = (chargerType == null || chargerType.isBlank()) ? "Unknown" : chargerType.trim();
        if (powerKw != null && powerKw.compareTo(BigDecimal.ZERO) > 0) {
            return powerKw.stripTrailingZeros().toPlainString() + "kW " + safeType;
        }
        return safeType;
    }
}
