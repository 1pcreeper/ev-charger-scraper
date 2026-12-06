package project.domain.model.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class UserResponseDTO {
    private Long id;
    private String name;
//    private UserRole role;
//    private ActivationStatus status;
}