package project.domain.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import project.domain.model.entity.AuthSession;
import project.domain.repository.base.AbstractBaseRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AuthSessionRepository extends AbstractBaseRepository<AuthSession, Long> {
    Optional<AuthSession> findBySessionUid(UUID sessionUid);

    List<AuthSession> findByUser_IdAndRevokedAtIsNull(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM AuthSession s WHERE s.sessionUid = :sessionUid")
    Optional<AuthSession> findForUpdateBySessionUid(@Param("sessionUid") UUID sessionUid);
}
