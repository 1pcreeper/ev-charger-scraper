package project.domain.properties;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "auth")
public class AuthProperties {
    private String issuer = "domain-service";
    private String audience = "domain-api";
    private Duration accessTokenTtl = Duration.ofMinutes(15);
    private Duration refreshTokenTtl = Duration.ofDays(7);
    private Cookie cookie = new Cookie();

    @Getter
    @Setter
    public static class Cookie {
        private String accessName = "domain_access";
        private String refreshName = "domain_refresh";
        private String accessPath = "/";
        private String refreshPath = "/api/v1/auth/refresh";
        private String sameSite = "Strict";
        private boolean secure;
    }
}
