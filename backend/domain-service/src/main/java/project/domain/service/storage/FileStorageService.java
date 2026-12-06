package project.domain.service.storage;

import org.springframework.core.io.Resource;

import java.util.UUID;

public interface FileStorageService {
    void store(UUID objectKey, byte[] bytes);

    Resource open(UUID objectKey);

    void delete(UUID objectKey);
}
