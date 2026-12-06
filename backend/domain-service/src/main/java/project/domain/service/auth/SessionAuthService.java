package project.domain.service.auth;

import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import project.domain.mapper.UserMapper;
import project.domain.model.bo.AuthTokensBO;
import project.domain.model.entity.AuthSession;
import project.domain.model.entity.User;
import project.domain.model.entity.UserSecurity;
import project.domain.properties.AuthProperties;
import project.domain.service.checker.AccountCheckerService;
import project.domain.service.manager.AuthSessionManagerService;
import project.domain.service.manager.UserManagerService;
import project.domain.service.manager.UserSecurityManagerService;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class SessionAuthService {
    private final AuthSessionManagerService authSessionManagerService;
    private final UserSecurityManagerService userSecurityManagerService;
    private final UserManagerService userManagerService;
    private final AccountCheckerService accountCheckerService;
    private final TokenGeneratorAuthService tokenGeneratorAuthService;
    private final JwtAuthService jwtAuthService;
    private final UserMapper userMapper;
    private final AuthProperties authProperties;
    private final Clock clock;

    @Autowired
    public SessionAuthService(
            AuthSessionManagerService authSessionManagerService,
            UserSecurityManagerService userSecurityManagerService,
            UserManagerService userManagerService,
            AccountCheckerService accountCheckerService,
            TokenGeneratorAuthService tokenGeneratorAuthService,
            JwtAuthService jwtAuthService,
            UserMapper userMapper,
            AuthProperties authProperties,
            Clock clock
    ) {
        this.authSessionManagerService = authSessionManagerService;
        this.userSecurityManagerService = userSecurityManagerService;
        this.userManagerService = userManagerService;
        this.accountCheckerService = accountCheckerService;
        this.tokenGeneratorAuthService = tokenGeneratorAuthService;
        this.jwtAuthService = jwtAuthService;
        this.userMapper = userMapper;
        this.authProperties = authProperties;
        this.clock = clock;
    }

    @Transactional
    public AuthTokensBO createSession(User user, String ipAddress, String userAgent, boolean browser) {
        Instant now = clock.instant();
        UserSecurity security = userSecurityManagerService.findByUserId(user.getId()).orElse(null);
        accountCheckerService.checkUsableAccount(user, security);

        UUID sessionUid = UUID.randomUUID();
        String refreshToken = browser ? sessionUid + "." + tokenGeneratorAuthService.generateToken() : null;
        Instant expiresAt = now.plus(browser
                ? authProperties.getRefreshTokenTtl()
                : authProperties.getAccessTokenTtl());

        AuthSession session = AuthSession.builder()
                .sessionUid(sessionUid)
                .user(user)
                .refreshTokenHash(browser ? tokenGeneratorAuthService.hashToken(refreshToken) : null)
                .createdAt(now)
                .expiresAt(expiresAt)
                .refreshExpiresAt(browser ? expiresAt : null)
                .ipAddress(truncate(ipAddress, 64))
                .userAgent(truncate(userAgent, 512))
                .build();
        authSessionManagerService.save(session);
        return issueTokens(session, refreshToken);
    }

    @Transactional(readOnly = true)
    public AuthSession authenticate(String accessToken) {
        Claims claims = jwtAuthService.parse(accessToken);
        UUID sessionUid = parseSessionUid(claims.getId());
        AuthSession session = authSessionManagerService.findBySessionUid(sessionUid)
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
        Instant now = clock.instant();
        checkActiveSession(session, now);

        UserSecurity security = userSecurityManagerService.findByUserId(session.getUser().getId()).orElse(null);
        User user = userManagerService.findById(session.getUser().getId());
        accountCheckerService.checkUsableAccount(user, security);
        session.setUser(user);
        Instant issuedAt = claims.getIssuedAt().toInstant();
        if (security != null
                && security.getPasswordChangedAt() != null
                && !issuedAt.isAfter(security.getPasswordChangedAt())) {
            throw new BadCredentialsException("Invalid credentials");
        }
        return session;
    }

    @Transactional(noRollbackFor = BadCredentialsException.class)
    public AuthTokensBO refresh(String refreshToken) {
        UUID sessionUid = parseRefreshToken(refreshToken);
        AuthSession session = authSessionManagerService.findForUpdateBySessionUid(sessionUid)
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
        Instant now = clock.instant();
        checkActiveSession(session, now);
        if (session.getRefreshExpiresAt() == null || !session.getRefreshExpiresAt().isAfter(now)) {
            throw new BadCredentialsException("Invalid credentials");
        }

        if (!tokenGeneratorAuthService.hashMatches(refreshToken, session.getRefreshTokenHash())) {
            session.setRevokedAt(now);
            authSessionManagerService.save(session);
            throw new BadCredentialsException("Invalid credentials");
        }

        accountCheckerService.checkUsableAccount(
                session.getUser(),
                userSecurityManagerService.findByUserId(session.getUser().getId()).orElse(null)
        );
        String nextRefreshToken = sessionUid + "." + tokenGeneratorAuthService.generateToken();
        session.setRefreshTokenHash(tokenGeneratorAuthService.hashToken(nextRefreshToken));
        session.setLastRefreshedAt(now);
        authSessionManagerService.save(session);
        return issueTokens(session, nextRefreshToken);
    }

    @Transactional(readOnly = true)
    public AuthSession requireCurrentSession(Authentication authentication) {
        if (authentication == null || !(authentication.getDetails() instanceof UUID sessionUid)) {
            throw new BadCredentialsException("Invalid credentials");
        }
        AuthSession session = authSessionManagerService.findBySessionUid(sessionUid)
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
        checkActiveSession(session, clock.instant());
        User user = userManagerService.findById(session.getUser().getId());
        UserSecurity security = userSecurityManagerService.findByUserId(user.getId()).orElse(null);
        accountCheckerService.checkUsableAccount(user, security);
        session.setUser(user);
        return session;
    }

    @Transactional
    public void revoke(UUID sessionUid) {
        authSessionManagerService.findBySessionUid(sessionUid).ifPresent(session -> {
            session.setRevokedAt(clock.instant());
            authSessionManagerService.save(session);
        });
    }

    @Transactional
    public void revokeAllForUser(Long userId) {
        Instant now = clock.instant();
        authSessionManagerService.findActiveByUserId(userId).forEach(session -> {
            session.setRevokedAt(now);
            authSessionManagerService.save(session);
        });
    }

    private AuthTokensBO issueTokens(AuthSession session, String refreshToken) {
        Instant now = clock.instant();
        Instant candidateExpiry = now.plus(authProperties.getAccessTokenTtl());
        Instant accessExpiry = candidateExpiry.isBefore(session.getExpiresAt())
                ? candidateExpiry
                : session.getExpiresAt();
        String accessToken = jwtAuthService.generateToken(session.getUser(), session.getSessionUid(), accessExpiry);
        return AuthTokensBO.builder()
                .user(userMapper.toUserResponseDTO(session.getUser()))
                .sessionUid(session.getSessionUid())
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresAt(accessExpiry)
                .refreshExpiresAt(session.getRefreshExpiresAt())
                .build();
    }

    private void checkActiveSession(AuthSession session, Instant now) {
        if (session.getRevokedAt() != null || !session.getExpiresAt().isAfter(now)) {
            throw new BadCredentialsException("Invalid credentials");
        }
    }

    private UUID parseSessionUid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new BadCredentialsException("Invalid credentials");
        }
    }

    private UUID parseRefreshToken(String token) {
        if (token == null) {
            throw new BadCredentialsException("Invalid credentials");
        }
        int separator = token.indexOf('.');
        if (separator <= 0 || separator == token.length() - 1) {
            throw new BadCredentialsException("Invalid credentials");
        }
        return parseSessionUid(token.substring(0, separator));
    }

    private String truncate(String value, int maximumLength) {
        if (value == null || value.length() <= maximumLength) {
            return value;
        }
        return value.substring(0, maximumLength);
    }
}
