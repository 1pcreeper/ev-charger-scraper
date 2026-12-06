package project.domain.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import project.domain.model.entity.FileAsset;
import project.domain.repository.base.AbstractBaseRepository;

import java.util.Optional;
import java.util.UUID;

public interface FileAssetRepository extends AbstractBaseRepository<FileAsset, Long> {
    Optional<FileAsset> findByObjectKey(UUID objectKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT file FROM FileAsset file WHERE file.id = :id")
    Optional<FileAsset> findForUpdateById(@Param("id") Long id);
}
