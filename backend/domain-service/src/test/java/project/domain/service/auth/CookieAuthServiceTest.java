package project.domain.service.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;
import project.domain.properties.AuthProperties;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class CookieAuthServiceTest {
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private AuthProperties properties;
    private CookieAuthService cookieAuthService;

    @BeforeEach
    void setUp() {
        properties = new AuthProperties();
        properties.setAccessTokenTtl(Duration.ofMinutes(15));
        properties.setRefreshTokenTtl(Duration.ofDays(7));
        properties.getCookie().setSecure(true);
        properties.getCookie().setAccessName("__Host-domain_access");
        properties.getCookie().setRefreshName("__Host-domain_refresh");
        properties.getCookie().setRefreshPath("/api/v1/auth/refresh");
        cookieAuthService = new CookieAuthService(
                properties,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void accessCookieUsesHostOnlySecurityAttributesAndRemainingLifetime() {
        ResponseCookie cookie = cookieAuthService.accessCookie("secret", NOW.plusSeconds(600));

        assertThat(cookie.getName()).isEqualTo("__Host-domain_access");
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.isSecure()).isTrue();
        assertThat(cookie.getPath()).isEqualTo("/");
        assertThat(cookie.getDomain()).isNull();
        assertThat(cookie.getSameSite()).isEqualTo("Strict");
        assertThat(cookie.getMaxAge()).isEqualTo(Duration.ofMinutes(10));
    }

    @Test
    void refreshCookieUsesRestrictedPath() {
        ResponseCookie cookie = cookieAuthService.refreshCookie("secret", NOW.plusSeconds(3600));

        assertThat(cookie.getPath()).isEqualTo("/api/v1/auth/refresh");
        assertThat(cookie.getMaxAge()).isEqualTo(Duration.ofHours(1));
    }

    @Test
    void clearingCookieExpiresItImmediately() {
        ResponseCookie cookie = cookieAuthService.clearAccessCookie();

        assertThat(cookie.getValue()).isEmpty();
        assertThat(cookie.getMaxAge()).isZero();
        assertThat(cookie.getPath()).isEqualTo("/");
    }
}
