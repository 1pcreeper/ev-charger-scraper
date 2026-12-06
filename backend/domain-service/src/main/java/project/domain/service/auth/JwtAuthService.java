package project.domain.service.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import project.domain.model.entity.User;
import project.domain.properties.AuthProperties;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtAuthService {
    private final AuthProperties authProperties;
    private final Clock clock;
    private final SecretKey signingKey;

    @Autowired
    public JwtAuthService(
            AuthProperties authProperties,
            Clock clock,
            @Value("${jwt.secret}") String jwtSecret
    ) {
        this(authProperties, clock, Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)));
    }

    JwtAuthService(AuthProperties authProperties, Clock clock, SecretKey signingKey) {
        this.authProperties = authProperties;
        this.clock = clock;
        this.signingKey = signingKey;
    }

    public String generateToken(User user, UUID sessionUid, Instant expiresAt) {
        Instant now = clock.instant();
        return Jwts.builder()
                .issuer(authProperties.getIssuer())
                .audience().add(authProperties.getAudience()).and()
                .subject(user.getId().toString())
                .id(sessionUid.toString())
                .claim("authorities", user.getRoles().stream().map(Enum::name).toList())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey)
                .compact();
    }

    public Claims parse(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(authProperties.getIssuer())
                    .requireAudience(authProperties.getAudience())
                    .clockSkewSeconds(0)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException exception) {
            throw new BadCredentialsException("Invalid credentials");
        }
    }
}
