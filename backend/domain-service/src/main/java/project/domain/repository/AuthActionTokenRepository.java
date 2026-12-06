package project.domain.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import project.domain.model.entity.AuthActionToken;
import project.domain.model.entity.enums.ActionTokenPurpose;
import project.domain.repository.base.AbstractBaseRepository;

import java.util.List;
import java.util.Optional;

public interface AuthActionTokenRepository extends AbstractBaseRepository<AuthActionToken, Long> {
    List<AuthActionToken> findByUser_IdAndPurposeAndConsumedAtIsNullAndRevokedAtIsNull(
            Long userId,
            ActionTokenPurpose purpose
    );

    List<AuthActionToken> findByUser_IdAndConsumedAtIsNullAndRevokedAtIsNull(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM AuthActionToken t WHERE t.tokenHash = :tokenHash")
    Optional<AuthActionToken> findForUpdateByTokenHash(@Param("tokenHash") String tokenHash);
}
