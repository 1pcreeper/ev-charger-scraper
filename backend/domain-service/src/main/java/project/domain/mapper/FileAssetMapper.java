package project.domain.mapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import project.domain.model.dto.response.FileAssetResponseDTO;
import project.domain.model.entity.FileAsset;

@Component
public class FileAssetMapper {
    private final String contextPath;

    @Autowired
    public FileAssetMapper(@Value("${server.servlet.context-path:}") String contextPath) {
        this.contextPath = contextPath;
    }

    public FileAssetResponseDTO toResponseDTO(FileAsset file) {
        return FileAssetResponseDTO.builder()
                .id(file.getId())
                .version(file.getVersion())
                .originalFilename(file.getOriginalFilename())
                .mediaKind(file.getMediaKind())
                .purpose(file.getPurpose())
                .mimeType(file.getMimeType())
                .byteSize(file.getByteSize())
                .sha256(file.getSha256())
                .status(file.getStatus())
                .downloadUrl(contextPath + "/files/" + file.getId() + "/content")
                .createdAt(file.getCreatedAt())
                .build();
    }
}
