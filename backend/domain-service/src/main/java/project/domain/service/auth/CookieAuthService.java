package project.domain.service.auth;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import project.domain.properties.AuthProperties;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;

@Service
public class CookieAuthService {
    private final AuthProperties authProperties;
    private final Clock clock;

    @Autowired
    public CookieAuthService(AuthProperties authProperties, Clock clock) {
        this.authProperties = authProperties;
        this.clock = clock;
    }

    public ResponseCookie accessCookie(String token, Instant expiresAt) {
        return cookie(
                authProperties.getCookie().getAccessName(),
                token,
                authProperties.getCookie().getAccessPath(),
                remainingLifetime(expiresAt)
        );
    }

    public ResponseCookie refreshCookie(String token, Instant expiresAt) {
        return cookie(
                authProperties.getCookie().getRefreshName(),
                token,
                authProperties.getCookie().getRefreshPath(),
                remainingLifetime(expiresAt)
        );
    }

    public ResponseCookie clearAccessCookie() {
        return cookie(
                authProperties.getCookie().getAccessName(),
                "",
                authProperties.getCookie().getAccessPath(),
                Duration.ZERO
        );
    }

    public ResponseCookie clearRefreshCookie() {
        return cookie(
                authProperties.getCookie().getRefreshName(),
                "",
                authProperties.getCookie().getRefreshPath(),
                Duration.ZERO
        );
    }

    public Optional<String> readAccessToken(HttpServletRequest request) {
        return readCookie(request, authProperties.getCookie().getAccessName());
    }

    public Optional<String> readRefreshToken(HttpServletRequest request) {
        return readCookie(request, authProperties.getCookie().getRefreshName());
    }

    private Optional<String> readCookie(HttpServletRequest request, String name) {
        if (request.getCookies() == null) {
            return Optional.empty();
        }
        return Arrays.stream(request.getCookies())
                .filter(cookie -> name.equals(cookie.getName()))
                .map(Cookie::getValue)
                .filter(value -> !value.isBlank())
                .findFirst();
    }

    private Duration remainingLifetime(Instant expiresAt) {
        Duration lifetime = Duration.between(clock.instant(), expiresAt);
        return lifetime.isNegative() ? Duration.ZERO : lifetime;
    }

    private ResponseCookie cookie(String name, String value, String path, Duration maxAge) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(authProperties.getCookie().isSecure())
                .sameSite(authProperties.getCookie().getSameSite())
                .path(path)
                .maxAge(maxAge)
                .build();
    }
}
