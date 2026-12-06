package project.domain.model.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import project.domain.model.dto.objects.ChargerHardwareDTO;
import project.domain.model.dto.objects.SpotSummaryDTO;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SpotDetailResponseDTO {
    private SpotSummaryDTO spot;
    private List<ChargerHardwareDTO> chargers;
}
