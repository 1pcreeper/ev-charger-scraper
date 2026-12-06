package project.domain.service.auth;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import project.domain.model.entity.User;
import project.domain.model.entity.enums.UserRole;
import project.domain.properties.AuthProperties;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtAuthServiceTest {

    @Test
    void tokenContainsRealUserRolesAndSessionId() {
        Instant now = Instant.now();
        AuthProperties properties = new AuthProperties();
        JwtAuthService jwtAuthService = new JwtAuthService(
                properties,
                Clock.fixed(now, ZoneOffset.UTC),
                "0123456789012345678901234567890123456789012345678901234567890123"
        );
        User user = User.builder()
                .name("ordinary.user")
                .password("encoded")
                .roles(Set.of(UserRole.USER))
                .build();
        user.setId(42L);
        UUID sessionUid = UUID.randomUUID();

        String token = jwtAuthService.generateToken(user, sessionUid, now.plusSeconds(600));
        Claims claims = jwtAuthService.parse(token);

        assertThat(claims.getSubject()).isEqualTo("42");
        assertThat(claims.getId()).isEqualTo(sessionUid.toString());
        assertThat(claims.getIssuer()).isEqualTo(properties.getIssuer());
        assertThat(claims.getAudience()).contains(properties.getAudience());
        assertThat(claims.get("authorities", java.util.List.class))
                .containsExactly(UserRole.USER.name())
                .doesNotContain(UserRole.ADMIN.name());
    }
}
