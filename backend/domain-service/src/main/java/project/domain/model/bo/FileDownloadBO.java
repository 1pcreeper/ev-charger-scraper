package project.domain.model.bo;

import org.springframework.core.io.Resource;

public record FileDownloadBO(Resource resource, String mimeType, String filename, long byteSize) {
}
