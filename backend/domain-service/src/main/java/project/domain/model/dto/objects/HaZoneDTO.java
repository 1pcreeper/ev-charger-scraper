package project.domain.model.dto.objects;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HaZoneDTO {
    private Long id;
    private String zoneCode;
    private String name;
    private double latitude;
    private double longitude;
    private boolean active;
}
