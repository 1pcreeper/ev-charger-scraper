package project.domain.service.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import project.domain.mapper.FileAssetMapper;
import project.domain.model.bo.FileDownloadBO;
import project.domain.model.bo.FileInspectionBO;
import project.domain.model.dto.request.FileUploadRequestDTO;
import project.domain.model.dto.response.FileAssetResponseDTO;
import project.domain.model.entity.FileAsset;
import project.domain.model.entity.User;
import project.domain.model.entity.enums.FileStatus;
import project.domain.model.exception.PropertyInvalidException;
import project.domain.model.exception.ResourceNotFoundException;
import project.domain.service.checker.FileCheckerService;
import project.domain.service.manager.FileAssetManagerService;
import project.domain.service.storage.FileInspectionService;
import project.domain.service.storage.FileStorageService;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
@ConditionalOnProperty(prefix = "file-storage", name = "enabled", havingValue = "true", matchIfMissing = true)
public class FileService {
    private final FileAssetManagerService fileAssetManagerService;
    private final FileCheckerService fileCheckerService;
    private final FileInspectionService fileInspectionService;
    private final FileStorageService fileStorageService;
    private final FileAssetMapper fileAssetMapper;
    private final AuditEventService auditEventService;

    @Autowired
    public FileService(
            FileAssetManagerService fileAssetManagerService,
            FileCheckerService fileCheckerService,
            FileInspectionService fileInspectionService,
            FileStorageService fileStorageService,
            FileAssetMapper fileAssetMapper,
            AuditEventService auditEventService
    ) {
        this.fileAssetManagerService = fileAssetManagerService;
        this.fileCheckerService = fileCheckerService;
        this.fileInspectionService = fileInspectionService;
        this.fileStorageService = fileStorageService;
        this.fileAssetMapper = fileAssetMapper;
        this.auditEventService = auditEventService;
    }

    @Transactional
    public FileAssetResponseDTO upload(Authentication authentication, FileUploadRequestDTO requestDTO) {
        User owner = principal(authentication);
        MultipartFile upload = requestDTO.getFile();
        fileCheckerService.checkUpload(upload, requestDTO.getPurpose());
        byte[] bytes = readBytes(upload);
        fileCheckerService.checkBytes(bytes);
        FileInspectionBO inspection = fileInspectionService.inspect(bytes);
        fileCheckerService.checkInspection(inspection, requestDTO.getPurpose(), bytes.length);

        UUID objectKey = UUID.randomUUID();
        fileStorageService.store(objectKey, bytes);
        deleteAfterRollback(objectKey);

        FileAsset file = FileAsset.builder()
                .owner(owner)
                .objectKey(objectKey)
                .originalFilename(safeFilename(upload.getOriginalFilename()))
                .mediaKind(inspection.mediaKind())
                .purpose(requestDTO.getPurpose())
                .mimeType(inspection.mimeType())
                .byteSize(bytes.length)
                .sha256(sha256(bytes))
                .status(FileStatus.READY)
                .build();
        FileAsset saved = fileAssetManagerService.saveAndFlush(file);
        auditEventService.record(owner, "FILE_UPLOADED", "FileAsset", saved.getId().toString(),
                Map.of("purpose", saved.getPurpose().name(), "byteSize", saved.getByteSize()));
        return fileAssetMapper.toResponseDTO(saved);
    }

    @Transactional(readOnly = true)
    public FileDownloadBO download(Authentication authentication, Long id) {
        FileAsset file = fileAssetManagerService.findById(id);
        fileCheckerService.checkDownloadAllowed(file, principal(authentication));
        return new FileDownloadBO(
                fileStorageService.open(file.getObjectKey()),
                file.getMimeType(),
                file.getOriginalFilename(),
                file.getByteSize()
        );
    }

    @Transactional
    public void remove(Authentication authentication, Long id, long expectedVersion) {
        User user = principal(authentication);
        FileAsset file = fileAssetManagerService.findForUpdateById(id)
                .orElseThrow(() -> new ResourceNotFoundException("File not found"));
        fileCheckerService.checkOwnerOrAdmin(file, user);
        fileCheckerService.checkExpectedVersion(file, expectedVersion);
        fileCheckerService.checkReady(file);
        file.setStatus(FileStatus.DELETED);
        fileAssetManagerService.saveAndFlush(file);
        deleteAfterCommit(file.getObjectKey());
        auditEventService.record(user, "FILE_REMOVED", "FileAsset", id.toString(), Map.of());
    }

    private User principal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof User user) {
            return user;
        }
        throw new org.springframework.security.authentication.BadCredentialsException("Authentication required");
    }

    private byte[] readBytes(MultipartFile upload) {
        try {
            return upload.getBytes();
        } catch (IOException exception) {
            throw new PropertyInvalidException("File cannot be read");
        }
    }

    private String safeFilename(String name) {
        if (name == null || name.isBlank()) {
            return "upload";
        }
        String safe = name.replaceAll("[\\\\/\\r\\n\\x00-\\x1f]", "_");
        return safe.substring(0, Math.min(255, safe.length()));
    }

    private String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private void deleteAfterRollback(UUID objectKey) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    deleteQuietly(objectKey, "rollback");
                }
            }
        });
    }

    private void deleteAfterCommit(UUID objectKey) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteQuietly(objectKey, "deletion");
            }
        });
    }

    private void deleteQuietly(UUID objectKey, String reason) {
        try {
            fileStorageService.delete(objectKey);
        } catch (RuntimeException exception) {
            log.error("Cannot remove file object {} after {}; reconciliation is required", objectKey, reason, exception);
        }
    }
}
