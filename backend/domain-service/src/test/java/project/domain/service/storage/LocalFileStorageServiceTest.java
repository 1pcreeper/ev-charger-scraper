package project.domain.service.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import project.domain.model.exception.ResourceNotFoundException;
import project.domain.model.exception.StateConflictException;
import project.domain.properties.FileStorageProperties;

import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalFileStorageServiceTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void storesReadsAndDeletesOpaqueObjectKeys() throws Exception {
        FileStorageProperties properties = new FileStorageProperties();
        properties.setRoot(temporaryDirectory);
        LocalFileStorageService storage = new LocalFileStorageService(properties);
        UUID key = UUID.randomUUID();

        storage.store(key, "stored-content".getBytes());

        assertThat(storage.open(key).getContentAsByteArray()).isEqualTo("stored-content".getBytes());
        assertThat(temporaryDirectory.resolve(key.toString())).isRegularFile();
        assertThatThrownBy(() -> storage.store(key, "duplicate".getBytes()))
                .isInstanceOf(StateConflictException.class);

        storage.delete(key);

        assertThat(temporaryDirectory.resolve(key.toString())).doesNotExist();
        assertThatThrownBy(() -> storage.open(key).getContentAsByteArray())
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
