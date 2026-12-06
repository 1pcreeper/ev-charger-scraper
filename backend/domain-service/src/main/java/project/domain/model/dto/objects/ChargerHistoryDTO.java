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
public class ChargerHistoryDTO {
    private ChargerHardwareDTO charger;
    private List<ChargerSnapshotPointDTO> snapshots;
}
