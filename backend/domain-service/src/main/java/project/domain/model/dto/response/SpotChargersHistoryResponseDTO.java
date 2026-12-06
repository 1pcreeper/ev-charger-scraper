package project.domain.model.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import project.domain.model.dto.objects.ChargerHistoryDTO;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SpotChargersHistoryResponseDTO {
    private Long spotId;
    private Instant start;
    private Instant end;
    private List<ChargerHistoryDTO> chargers;
}
