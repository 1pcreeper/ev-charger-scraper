package project.domain.model.dto.objects;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChargerTierUsageDTO {
    private String tierLabel;
    private String chargerType;
    private BigDecimal powerKw;
    private double avgUsageRate;
    private double avgInUse;
    private double avgChargingKw;
    private double chargingHoursPerDay;
    private double hoursPerBayPerDay;
    private long totalSamples;
    private long inUseSamples;
}
