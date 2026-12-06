package project.domain.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class EvBoyChargingStatusEvaluatorTest {

    @Test
    void fakeAvailableIsNeverCountedInUse() {
        assertThat(EvBoyChargingStatusEvaluator.evaluateInUse(false, true, "3-Charging")).isFalse();
        assertThat(EvBoyChargingStatusEvaluator.evaluateInUse(false, true, null)).isFalse();
    }

    @Test
    void actualChargingStatusTakesPrecedenceOverIsAvailableFalse() {
        assertThat(EvBoyChargingStatusEvaluator.evaluateInUse(false, false, "3-Charging")).isTrue();
        assertThat(EvBoyChargingStatusEvaluator.evaluateInUse(false, false, "6-Finishing")).isTrue();
        assertThat(EvBoyChargingStatusEvaluator.evaluateInUse(false, false, "充電")).isTrue();
        assertThat(EvBoyChargingStatusEvaluator.evaluateInUse(false, false, "Fault")).isFalse();
        assertThat(EvBoyChargingStatusEvaluator.evaluateInUse(false, false, "Offline")).isFalse();
    }

    @Test
    void blankActualStatusFallsBackToIsAvailable() {
        assertThat(EvBoyChargingStatusEvaluator.evaluateInUse(false, false, null)).isTrue();
        assertThat(EvBoyChargingStatusEvaluator.evaluateInUse(false, false, "  ")).isTrue();
        assertThat(EvBoyChargingStatusEvaluator.evaluateInUse(true, false, null)).isFalse();
    }

    @Test
    void chargerKeysAvoidParkingLotCollisionsAcrossSpots() {
        assertThat(EvBoyChargingStatusEvaluator.buildChargerKey(10L, "302591", "E-01"))
                .isEqualTo("ID:302591");
        assertThat(EvBoyChargingStatusEvaluator.buildChargerKey(10L, null, "E-01"))
                .isEqualTo("LOT:10:E-01");
        assertThat(EvBoyChargingStatusEvaluator.buildChargerKey(20L, null, "E-01"))
                .isEqualTo("LOT:20:E-01");
    }

    @Test
    void tierLabelFormatsPowerAndType() {
        assertThat(EvBoyChargingStatusEvaluator.formatTierLabel("快充", new BigDecimal("50.00")))
                .isEqualTo("50kW 快充");
        assertThat(EvBoyChargingStatusEvaluator.formatTierLabel("", null))
                .isEqualTo("Unknown");
    }
}
