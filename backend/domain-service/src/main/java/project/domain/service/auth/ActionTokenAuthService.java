package project.domain.service.auth;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import project.domain.model.entity.AuthActionToken;
import project.domain.model.entity.User;
import project.domain.model.entity.enums.ActionTokenPurpose;
import project.domain.service.manager.AuthActionTokenManagerService;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Service
public class ActionTokenAuthService {
    private final AuthActionTokenManagerService authActionTokenManagerService;
    private final TokenGeneratorAuthService tokenGeneratorAuthService;
    private final Clock clock;

    @Autowired
    public ActionTokenAuthService(
            AuthActionTokenManagerService authActionTokenManagerService,
            TokenGeneratorAuthService tokenGeneratorAuthService,
            Clock clock
    ) {
        this.authActionTokenManagerService = authActionTokenManagerService;
        this.tokenGeneratorAuthService = tokenGeneratorAuthService;
        this.clock = clock;
    }

    @Transactional
    public String issue(User user, ActionTokenPurpose purpose, String target, Duration lifetime) {
        Instant now = clock.instant();
        authActionTokenManagerService.findActiveByUserIdAndPurpose(user.getId(), purpose)
                .forEach(token -> {
                    token.setRevokedAt(now);
                    authActionTokenManagerService.save(token);
                });

        String rawToken = tokenGeneratorAuthService.generateToken();
        authActionTokenManagerService.save(AuthActionToken.builder()
                .user(user)
                .purpose(purpose)
                .tokenHash(tokenGeneratorAuthService.hashToken(rawToken))
                .target(target)
                .createdAt(now)
                .expiresAt(now.plus(lifetime))
                .build());
        return rawToken;
    }

    @Transactional
    public AuthActionToken requireUsable(String rawToken, ActionTokenPurpose purpose) {
        String tokenHash = tokenGeneratorAuthService.hashToken(rawToken);
        AuthActionToken token = authActionTokenManagerService.findForUpdateByTokenHash(tokenHash)
                .orElseThrow(() -> new BadCredentialsException("Invalid or expired token"));
        Instant now = clock.instant();
        if (token.getPurpose() != purpose
                || token.getConsumedAt() != null
                || token.getRevokedAt() != null
                || !token.getExpiresAt().isAfter(now)) {
            throw new BadCredentialsException("Invalid or expired token");
        }
        return token;
    }

    @Transactional
    public void consume(AuthActionToken token) {
        if (token.getConsumedAt() != null || token.getRevokedAt() != null) {
            throw new BadCredentialsException("Invalid or expired token");
        }
        token.setConsumedAt(clock.instant());
        authActionTokenManagerService.save(token);
    }

    @Transactional
    public void revokeAllForUser(Long userId) {
        Instant now = clock.instant();
        authActionTokenManagerService.findActiveByUserId(userId).forEach(token -> {
            token.setRevokedAt(now);
            authActionTokenManagerService.save(token);
        });
    }
}
