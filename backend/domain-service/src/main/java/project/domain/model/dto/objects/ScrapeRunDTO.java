package project.domain.model.dto.objects;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import project.domain.model.entity.enums.ScrapeStatus;
import project.domain.model.entity.enums.ScrapeTriggerSource;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScrapeRunDTO {
    private Long id;
    private Instant scrapedAt;
    private Instant completedAt;
    private ScrapeStatus status;
    private ScrapeTriggerSource triggerSource;
    private int spotCount;
    private int chargerCount;
    private Integer durationMs;
    private String errorMessage;
}
