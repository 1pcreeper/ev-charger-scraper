package project.domain.model.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import project.domain.model.dto.objects.HourlyFlowBucketDTO;
import project.domain.model.entity.enums.DayTypeFilter;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SpotHourlyProfileResponseDTO {
    private Long spotId;
    private String spotName;
    private Instant start;
    private Instant end;
    private DayTypeFilter dayFilter;
    private String timezone;
    private Integer peakHour;
    private String peakHourLabel;
    private double peakAvgChargingKw;
    private double peakAvgInUse;
    private List<HourlyFlowBucketDTO> hourlyFlow;
}
