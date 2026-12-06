package project.domain.properties;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "evboy.scraper")
public class EvBoyProperties {
    private boolean schedulingEnabled = true;
    private boolean runOnStartup = false;
    private long intervalMs = 900_000L;
    private String timezone = "Asia/Hong_Kong";
}
