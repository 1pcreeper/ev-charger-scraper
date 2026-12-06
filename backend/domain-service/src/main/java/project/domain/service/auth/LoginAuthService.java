package project.domain.service.auth;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import project.domain.model.bo.AuthTokensBO;
import project.domain.model.dto.request.LoginRequestDTO;
import project.domain.model.entity.User;
import project.domain.model.exception.ResourceNotFoundException;
import project.domain.service.common.UserService;

@Service
public class LoginAuthService {
    private final UserService userService;
    private final AuthenticationManager authenticationManager;
    private final SessionAuthService sessionAuthService;

    @Autowired
    public LoginAuthService(
            UserService userService,
            AuthenticationManager authenticationManager,
            SessionAuthService sessionAuthService
    ) {
        this.userService = userService;
        this.authenticationManager = authenticationManager;
        this.sessionAuthService = sessionAuthService;
    }

    public AuthTokensBO browserLogin(LoginRequestDTO requestDto, String ipAddress, String userAgent) {
        return authenticate(requestDto, ipAddress, userAgent, true);
    }

    public AuthTokensBO apiLogin(LoginRequestDTO requestDto, String ipAddress, String userAgent) {
        return authenticate(requestDto, ipAddress, userAgent, false);
    }

    private AuthTokensBO authenticate(
            LoginRequestDTO requestDto,
            String ipAddress,
            String userAgent,
            boolean browser
    ) {
        Long userId;
        try {
            userId = userService.findByName(requestDto.getName()).getId();
        } catch (ResourceNotFoundException exception) {
            throw new BadCredentialsException("Invalid credentials");
        }
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(userId, requestDto.getPassword())
        );
        if (!authentication.isAuthenticated() || !(authentication.getPrincipal() instanceof User user)) {
            throw new BadCredentialsException("Invalid credentials");
        }
        return sessionAuthService.createSession(user, ipAddress, userAgent, browser);
    }
}
