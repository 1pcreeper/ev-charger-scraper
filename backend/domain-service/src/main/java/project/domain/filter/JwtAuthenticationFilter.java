package project.domain.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import project.domain.handler.JsonSecurityErrorHandler;
import project.domain.model.entity.AuthSession;
import project.domain.model.entity.User;
import project.domain.service.auth.CookieAuthService;
import project.domain.service.auth.SessionAuthService;

import java.io.IOException;

public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final SessionAuthService sessionAuthService;
    private final CookieAuthService cookieAuthService;
    private final JsonSecurityErrorHandler errorHandler;

    public JwtAuthenticationFilter(
            SessionAuthService sessionAuthService,
            CookieAuthService cookieAuthService,
            JsonSecurityErrorHandler errorHandler
    ) {
        this.sessionAuthService = sessionAuthService;
        this.cookieAuthService = cookieAuthService;
        this.errorHandler = errorHandler;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        boolean bearer = header != null;
        String token = null;

        if (bearer) {
            if (!header.startsWith("Bearer ") || header.substring(7).isBlank()) {
                errorHandler.commence(request, response, new BadCredentialsException("Invalid credentials"));
                return;
            }
            token = header.substring(7);
        } else {
            token = cookieAuthService.readAccessToken(request).orElse(null);
        }

        if (token != null) {
            try {
                AuthSession session = sessionAuthService.authenticate(token);
                User user = session.getUser();
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                authentication.setDetails(session.getSessionUid());
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (BadCredentialsException exception) {
                SecurityContextHolder.clearContext();
                if (bearer) {
                    errorHandler.commence(request, response, exception);
                    return;
                }
                response.addHeader(HttpHeaders.SET_COOKIE, cookieAuthService.clearAccessCookie().toString());
                response.addHeader(HttpHeaders.SET_COOKIE, cookieAuthService.clearRefreshCookie().toString());
            }
        }

        filterChain.doFilter(request, response);
    }
}
