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
public class SpotUsageSummaryDTO {
    private Long spotId;
    private String spotName;
    private Integer regionCode;
    private String serviceProviderName;
    private String address;
    private double latitude;
    private double longitude;
    private Double distanceMeters;
    private String linkedZoneCode;
    private String linkedZoneName;
    private int totalChargers;
    private List<PeriodUsagePointDTO> periods;
}
