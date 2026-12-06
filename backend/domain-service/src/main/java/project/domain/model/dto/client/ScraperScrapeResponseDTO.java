package project.domain.model.dto.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ScraperScrapeResponseDTO {
    private boolean success;
    private Instant scrapedAt;
    private Integer durationMs;
    private Integer stationCount;
    private List<ScraperRawStationDTO> stations;
}
