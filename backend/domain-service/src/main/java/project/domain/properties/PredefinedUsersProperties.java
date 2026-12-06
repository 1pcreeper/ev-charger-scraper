package project.domain.properties;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "bootstrap.predefined-users")
public class PredefinedUsersProperties {
    private boolean enabled = true;
    private String adminPassword;
    private String staffPassword;
    private String bossPassword;
}
