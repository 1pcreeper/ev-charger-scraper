package project.domain.model.dto.response;

import lombok.Builder;
import lombok.Data;
import project.domain.model.dto.response.UserResponseDTO;

import java.time.Instant;

@Data
@Builder
public class LoginResponseDTO {
    private UserResponseDTO user;
    private Instant expiresAt;
}
