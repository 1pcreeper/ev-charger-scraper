package project.domain.service.checker;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import project.domain.model.bo.FileInspectionBO;
import project.domain.model.entity.FileAsset;
import project.domain.model.entity.User;
import project.domain.model.entity.enums.FileMediaKind;
import project.domain.model.entity.enums.FilePurpose;
import project.domain.model.entity.enums.FileStatus;
import project.domain.model.entity.enums.UserRole;
import project.domain.model.exception.PropertyInvalidException;
import project.domain.model.exception.ResourceNotFoundException;
import project.domain.model.exception.StateConflictException;
import project.domain.properties.FileStorageProperties;

import java.util.Objects;

@Service
public class FileCheckerService {
    private final FileStorageProperties properties;

    @Autowired
    public FileCheckerService(FileStorageProperties properties) {
        this.properties = properties;
    }

    public void checkUpload(MultipartFile file, FilePurpose purpose) {
        if (file == null || file.isEmpty()) {
            throw new PropertyInvalidException("File must not be empty");
        }
        if (purpose == null) {
            throw new PropertyInvalidException("File purpose is required");
        }
        checkSize(file.getSize(), properties.getMaxFileSize().toBytes(), "File");
    }

    public void checkBytes(byte[] bytes) {
        checkSize(bytes.length, properties.getMaxFileSize().toBytes(), "File");
    }

    public void checkInspection(FileInspectionBO inspection, FilePurpose purpose, long byteSize) {
        if (purpose == FilePurpose.PROFILE && inspection.mediaKind() != FileMediaKind.IMAGE) {
            throw new PropertyInvalidException("Profile files must be images");
        }
        if (purpose == FilePurpose.DOCUMENT && inspection.mediaKind() != FileMediaKind.PDF) {
            throw new PropertyInvalidException("Document files must be PDFs");
        }
        if (inspection.mediaKind() == FileMediaKind.IMAGE) {
            checkSize(byteSize, properties.getMaxImageSize().toBytes(), "Image");
        }
    }

    public void checkDownloadAllowed(FileAsset file, User user) {
        if (file.getStatus() != FileStatus.READY || !canManage(file, user)) {
            throw new ResourceNotFoundException("File not found");
        }
    }

    public void checkOwnerOrAdmin(FileAsset file, User user) {
        if (!canManage(file, user)) {
            throw new AccessDeniedException("File owner or administrator required");
        }
    }

    public void checkExpectedVersion(FileAsset file, long expectedVersion) {
        if (!Objects.equals(file.getVersion(), expectedVersion)) {
            throw new StateConflictException("File has changed. Reload and try again.");
        }
    }

    public void checkReady(FileAsset file) {
        if (file.getStatus() != FileStatus.READY) {
            throw new StateConflictException("File is already deleted");
        }
    }

    private boolean canManage(FileAsset file, User user) {
        return user != null && (Objects.equals(file.getOwner().getId(), user.getId())
                || user.getRoles().contains(UserRole.ADMIN));
    }

    private void checkSize(long actual, long maximum, String label) {
        if (actual <= 0 || actual > maximum) {
            throw new PropertyInvalidException(label + " exceeds the allowed size limit");
        }
    }
}
