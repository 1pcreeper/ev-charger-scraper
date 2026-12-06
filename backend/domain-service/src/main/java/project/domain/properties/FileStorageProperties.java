package project.domain.properties;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;

import java.nio.file.Path;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "file-storage")
public class FileStorageProperties {
    private boolean enabled = true;
    private String provider = "local";
    private Path root = Path.of("./data/files");
    private DataSize maxFileSize = DataSize.ofMegabytes(10);
    private DataSize maxImageSize = DataSize.ofMegabytes(2);
    private int maxImageDimension = 8000;
}
