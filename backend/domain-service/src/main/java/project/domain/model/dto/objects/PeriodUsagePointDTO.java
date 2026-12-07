package project.domain.model.dto.objects;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PeriodUsagePointDTO {
    private String periodKey;
    private double avgUsageRate;
    private double avgInUse;
    private double totalChargingKw;
    private double chargingHoursPerDay;
    private double hoursPerBayPerDay;
    private List<ChargerTierUsageDTO> chargerTiers;
}
