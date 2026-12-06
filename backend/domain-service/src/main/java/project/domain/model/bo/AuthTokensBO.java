package project.domain.model.bo;

import lombok.Builder;
import lombok.Getter;
import project.domain.model.dto.response.UserResponseDTO;

import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class AuthTokensBO {
    private UserResponseDTO user;
    private UUID sessionUid;
    private String accessToken;
    private String refreshToken;
    private Instant expiresAt;
    private Instant refreshExpiresAt;
}
