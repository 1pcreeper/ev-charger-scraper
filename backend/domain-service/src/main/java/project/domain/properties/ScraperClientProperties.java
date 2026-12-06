package project.domain.properties;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "clients.scraper")
public class ScraperClientProperties {
    private String url = "http://localhost:5001";
    private String apiKey = "";
}
