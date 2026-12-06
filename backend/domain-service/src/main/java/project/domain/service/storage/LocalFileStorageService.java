package project.domain.service.storage;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import project.domain.model.exception.PropertyInvalidException;
import project.domain.model.exception.ResourceNotFoundException;
import project.domain.model.exception.StateConflictException;
import project.domain.properties.FileStorageProperties;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

@Service
@Slf4j
@ConditionalOnExpression("${file-storage.enabled:true} && '${file-storage.provider:local}' == 'local'")
public class LocalFileStorageService implements FileStorageService {
    private final Path root;

    @Autowired
    public LocalFileStorageService(FileStorageProperties properties) {
        try {
            Path configuredRoot = properties.getRoot().toAbsolutePath().normalize();
            Files.createDirectories(configuredRoot);
            root = configuredRoot.toRealPath();
            log.info("Local file storage initialized at {}", root);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot initialize local file storage", exception);
        }
    }

    @Override
    public void store(UUID objectKey, byte[] bytes) {
        Path target = objectPath(objectKey);
        boolean created = false;
        try (OutputStream output = Files.newOutputStream(
                target,
                StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE,
                LinkOption.NOFOLLOW_LINKS
        )) {
            created = true;
            output.write(bytes);
        } catch (FileAlreadyExistsException exception) {
            throw new StateConflictException("File storage key already exists");
        } catch (IOException exception) {
            if (created) {
                deletePartialFile(target, exception);
            }
            throw new IllegalStateException("Cannot store file", exception);
        }
    }

    @Override
    public Resource open(UUID objectKey) {
        Path target = objectPath(objectKey);
        if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) {
            throw new ResourceNotFoundException("File bytes not found");
        }
        return new FileSystemResource(target);
    }

    @Override
    public void delete(UUID objectKey) {
        Path target = objectPath(objectKey);
        if (Files.isSymbolicLink(target)) {
            throw new PropertyInvalidException("Invalid file storage object");
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot delete file", exception);
        }
    }

    private Path objectPath(UUID objectKey) {
        if (objectKey == null) {
            throw new PropertyInvalidException("File storage key is required");
        }
        Path target = root.resolve(objectKey.toString()).normalize();
        if (!target.startsWith(root)) {
            throw new PropertyInvalidException("Invalid file storage key");
        }
        return target;
    }

    private void deletePartialFile(Path target, IOException original) {
        try {
            Files.deleteIfExists(target);
        } catch (IOException cleanup) {
            original.addSuppressed(cleanup);
        }
    }
}
