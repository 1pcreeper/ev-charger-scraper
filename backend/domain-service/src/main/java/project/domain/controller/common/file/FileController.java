package project.domain.controller.common.file;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import project.domain.model.bo.FileDownloadBO;
import project.domain.model.dto.base.response.APIBaseResponseDTO;
import project.domain.model.dto.request.FileUploadRequestDTO;
import project.domain.model.dto.response.FileAssetResponseDTO;
import project.domain.service.common.FileService;

import java.nio.charset.StandardCharsets;

@RestController
@Validated
@RequestMapping("/files")
@Secured({"ADMIN", "USER"})
@ConditionalOnProperty(prefix = "file-storage", name = "enabled", havingValue = "true", matchIfMissing = true)
public class FileController {
    private final FileService fileService;

    @Autowired
    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<APIBaseResponseDTO<FileAssetResponseDTO>> upload(
            Authentication authentication,
            @ModelAttribute @Valid FileUploadRequestDTO requestDTO
    ) {
        return ResponseEntity.status(201)
                .body(APIBaseResponseDTO.success(fileService.upload(authentication, requestDTO)));
    }

    @GetMapping("/{id}/content")
    public ResponseEntity<Resource> download(Authentication authentication, @PathVariable @Positive Long id) {
        FileDownloadBO file = fileService.download(authentication, id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.mimeType()))
                .contentLength(file.byteSize())
                .header("X-Content-Type-Options", "nosniff")
                .header("Cache-Control", "private, no-store")
                .header("Content-Disposition", ContentDisposition.attachment()
                        .filename(file.filename(), StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .body(file.resource());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<APIBaseResponseDTO<Void>> remove(
            Authentication authentication,
            @PathVariable @Positive Long id,
            @RequestParam @PositiveOrZero long expectedVersion
    ) {
        fileService.remove(authentication, id, expectedVersion);
        return ResponseEntity.ok(APIBaseResponseDTO.success(null));
    }
}
