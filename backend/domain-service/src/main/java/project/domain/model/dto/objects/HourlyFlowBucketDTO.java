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
public class HourlyFlowBucketDTO {
    private int hour;
    private String hourLabel;
    private double avgUsageRate;
    private double avgInUse;
    private double avgChargingKw;
    private long sampleScrapes;
    private List<ChargerTierUsageDTO> tiers;
}
