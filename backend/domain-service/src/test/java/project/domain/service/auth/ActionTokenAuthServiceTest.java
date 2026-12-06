package project.domain.service.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import project.domain.model.entity.AuthActionToken;
import project.domain.model.entity.User;
import project.domain.model.entity.enums.ActionTokenPurpose;
import project.domain.service.manager.AuthActionTokenManagerService;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActionTokenAuthServiceTest {
    @Mock
    private AuthActionTokenManagerService tokenManagerService;

    private TokenGeneratorAuthService tokenGenerator = new TokenGeneratorAuthService();

    @Test
    void issuePersistsOnlyTokenHash() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        ActionTokenAuthService service = new ActionTokenAuthService(
                tokenManagerService,
                tokenGenerator,
                Clock.fixed(now, ZoneOffset.UTC)
        );
        User user = User.builder().name("user").build();
        user.setId(1L);
        when(tokenManagerService.findActiveByUserIdAndPurpose(1L, ActionTokenPurpose.PASSWORD_RESET))
                .thenReturn(List.of());

        String rawToken = service.issue(user, ActionTokenPurpose.PASSWORD_RESET, null, Duration.ofHours(1));

        ArgumentCaptor<AuthActionToken> captor = ArgumentCaptor.forClass(AuthActionToken.class);
        verify(tokenManagerService).save(captor.capture());
        AuthActionToken saved = captor.getValue();
        assertThat(saved.getTokenHash()).isEqualTo(tokenGenerator.hashToken(rawToken));
        assertThat(saved.getTokenHash()).isNotEqualTo(rawToken);
        assertThat(saved.getCreatedAt()).isEqualTo(now);
        assertThat(saved.getExpiresAt()).isEqualTo(now.plus(Duration.ofHours(1)));
    }
}
