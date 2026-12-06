package project.domain.properties;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "cache.caffeine")
public class CacheProperties {
    private long maximumSize = 10_000;
    private Duration expireAfterWrite = Duration.ofMinutes(30);
}
