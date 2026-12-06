package project.domain.controller.common.auth;

import jakarta.annotation.security.PermitAll;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import project.domain.model.bo.AuthTokensBO;
import project.domain.model.dto.base.response.APIBaseResponseDTO;
import project.domain.model.dto.request.AccountCloseRequestDTO;
import project.domain.model.dto.request.LoginRequestDTO;
import project.domain.model.dto.request.PasswordChangeRequestDTO;
import project.domain.model.dto.request.PasswordResetRequestDTO;
import project.domain.model.dto.request.UserRequestDTO;
import project.domain.model.dto.response.LoginResponseDTO;
import project.domain.model.dto.response.TokenResponseDTO;
import project.domain.model.dto.response.UserPrincipalResponseDTO;
import project.domain.model.dto.response.UserResponseDTO;
import project.domain.model.entity.AuthSession;
import project.domain.model.entity.User;
import project.domain.service.auth.AccountAuthService;
import project.domain.service.auth.CookieAuthService;
import project.domain.service.auth.LoginAuthService;
import project.domain.service.auth.PasswordAuthService;
import project.domain.service.auth.SessionAuthService;
import project.domain.service.common.UserService;

@RestController
@RequestMapping("/auth")
public class AuthController {
    private final LoginAuthService loginAuthService;
    private final SessionAuthService sessionAuthService;
    private final CookieAuthService cookieAuthService;
    private final PasswordAuthService passwordAuthService;
    private final AccountAuthService accountAuthService;
    private final UserService userService;

    @Autowired
    public AuthController(
            LoginAuthService loginAuthService,
            SessionAuthService sessionAuthService,
            CookieAuthService cookieAuthService,
            PasswordAuthService passwordAuthService,
            AccountAuthService accountAuthService,
            UserService userService
    ) {
        this.loginAuthService = loginAuthService;
        this.sessionAuthService = sessionAuthService;
        this.cookieAuthService = cookieAuthService;
        this.passwordAuthService = passwordAuthService;
        this.accountAuthService = accountAuthService;
        this.userService = userService;
    }

    @PostMapping("/login")
    @PermitAll
    public ResponseEntity<APIBaseResponseDTO<LoginResponseDTO>> login(
            @RequestBody @Valid LoginRequestDTO requestDto,
            HttpServletRequest request
    ) {
        AuthTokensBO tokens = loginAuthService.browserLogin(
                requestDto,
                request.getRemoteAddr(),
                request.getHeader(HttpHeaders.USER_AGENT)
        );
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                        cookieAuthService.accessCookie(tokens.getAccessToken(), tokens.getExpiresAt()).toString(),
                        cookieAuthService.refreshCookie(
                                tokens.getRefreshToken(),
                                tokens.getRefreshExpiresAt()
                        ).toString())
                .body(APIBaseResponseDTO.success(loginResponse(tokens)));
    }

    @PostMapping("/register")
    @PermitAll
    public ResponseEntity<APIBaseResponseDTO<UserResponseDTO>> register(
            @RequestBody @Valid UserRequestDTO requestDto
    ) {
        return ResponseEntity.ok(APIBaseResponseDTO.success(userService.createUser(requestDto)));
    }

    @PostMapping("/token")
    @PermitAll
    public ResponseEntity<APIBaseResponseDTO<TokenResponseDTO>> token(
            @RequestBody @Valid LoginRequestDTO requestDto,
            HttpServletRequest request
    ) {
        AuthTokensBO tokens = loginAuthService.apiLogin(
                requestDto,
                request.getRemoteAddr(),
                request.getHeader(HttpHeaders.USER_AGENT)
        );
        return ResponseEntity.ok(APIBaseResponseDTO.success(TokenResponseDTO.builder()
                .accessToken(tokens.getAccessToken())
                .tokenType("Bearer")
                .expiresAt(tokens.getExpiresAt())
                .build()));
    }

    @PostMapping("/refresh")
    @PermitAll
    public ResponseEntity<APIBaseResponseDTO<LoginResponseDTO>> refresh(HttpServletRequest request) {
        String refreshToken = cookieAuthService.readRefreshToken(request)
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
        AuthTokensBO tokens = sessionAuthService.refresh(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                        cookieAuthService.accessCookie(tokens.getAccessToken(), tokens.getExpiresAt()).toString(),
                        cookieAuthService.refreshCookie(
                                tokens.getRefreshToken(),
                                tokens.getRefreshExpiresAt()
                        ).toString())
                .body(APIBaseResponseDTO.success(loginResponse(tokens)));
    }

    @GetMapping({"/verify", "/session"})
    public ResponseEntity<APIBaseResponseDTO<UserPrincipalResponseDTO>> session(Authentication authentication) {
        AuthSession session = sessionAuthService.requireCurrentSession(authentication);
        return ResponseEntity.ok(APIBaseResponseDTO.success(userService.findMyself(session.getUser())));
    }

    @PostMapping("/logout")
    public ResponseEntity<APIBaseResponseDTO<Object>> logout(Authentication authentication) {
        AuthSession session = sessionAuthService.requireCurrentSession(authentication);
        sessionAuthService.revoke(session.getSessionUid());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                        cookieAuthService.clearAccessCookie().toString(),
                        cookieAuthService.clearRefreshCookie().toString())
                .body(APIBaseResponseDTO.success(null));
    }

    @PostMapping("/password/change")
    public ResponseEntity<APIBaseResponseDTO<Object>> changePassword(
            Authentication authentication,
            @RequestBody @Valid PasswordChangeRequestDTO requestDto
    ) {
        passwordAuthService.changePassword(currentUser(authentication).getId(), requestDto);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                        cookieAuthService.clearAccessCookie().toString(),
                        cookieAuthService.clearRefreshCookie().toString())
                .body(APIBaseResponseDTO.success(null));
    }

    @PostMapping("/password/reset")
    @PermitAll
    public ResponseEntity<APIBaseResponseDTO<Object>> resetPassword(
            @RequestBody @Valid PasswordResetRequestDTO requestDto
    ) {
        passwordAuthService.resetPassword(requestDto);
        return ResponseEntity.ok(APIBaseResponseDTO.success(null));
    }

    @PostMapping("/close")
    public ResponseEntity<APIBaseResponseDTO<Object>> closeAccount(
            Authentication authentication,
            @RequestBody @Valid AccountCloseRequestDTO requestDto
    ) {
        accountAuthService.closeAccount(currentUser(authentication).getId(), requestDto);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                        cookieAuthService.clearAccessCookie().toString(),
                        cookieAuthService.clearRefreshCookie().toString())
                .body(APIBaseResponseDTO.success(null));
    }

    private LoginResponseDTO loginResponse(AuthTokensBO tokens) {
        return LoginResponseDTO.builder()
                .user(tokens.getUser())
                .expiresAt(tokens.getExpiresAt())
                .build();
    }

    private User currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            throw new BadCredentialsException("Invalid credentials");
        }
        return user;
    }
}
