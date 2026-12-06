package project.domain.model.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import project.domain.model.entity.enums.FileMediaKind;
import project.domain.model.entity.enums.FilePurpose;
import project.domain.model.entity.enums.FileStatus;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileAssetResponseDTO {
    private Long id;
    private Long version;
    private String originalFilename;
    private FileMediaKind mediaKind;
    private FilePurpose purpose;
    private String mimeType;
    private long byteSize;
    private String sha256;
    private FileStatus status;
    private String downloadUrl;
    private Instant createdAt;
}
