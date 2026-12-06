package project.domain.model.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import project.domain.model.dto.objects.SpotUsageSummaryDTO;
import project.domain.model.entity.enums.TimeGranularity;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GeoUsageOverviewResponseDTO {
    private Double searchLat;
    private Double searchLng;
    private double radiusMeters;
    private Instant start;
    private Instant end;
    private TimeGranularity granularity;
    private String timezone;
    private List<SpotUsageSummaryDTO> spots;
}
