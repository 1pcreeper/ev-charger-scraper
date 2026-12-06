package project.domain.model.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class TokenResponseDTO {
    private String accessToken;
    private String tokenType;
    private Instant expiresAt;
}
