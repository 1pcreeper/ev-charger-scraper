package project.domain.service.manager;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.domain.model.entity.AuthActionToken;
import project.domain.model.entity.enums.ActionTokenPurpose;
import project.domain.repository.AuthActionTokenRepository;
import project.domain.service.base.AbstractBaseService;

import java.util.List;
import java.util.Optional;

@Service
public class AuthActionTokenManagerService extends AbstractBaseService<AuthActionToken, Long> {
    private final AuthActionTokenRepository authActionTokenRepository;

    @Autowired
    public AuthActionTokenManagerService(AuthActionTokenRepository authActionTokenRepository) {
        super(authActionTokenRepository, "AuthActionToken");
        this.authActionTokenRepository = authActionTokenRepository;
    }

    public List<AuthActionToken> findActiveByUserIdAndPurpose(Long userId, ActionTokenPurpose purpose) {
        return authActionTokenRepository
                .findByUser_IdAndPurposeAndConsumedAtIsNullAndRevokedAtIsNull(userId, purpose);
    }

    public List<AuthActionToken> findActiveByUserId(Long userId) {
        return authActionTokenRepository.findByUser_IdAndConsumedAtIsNullAndRevokedAtIsNull(userId);
    }

    public Optional<AuthActionToken> findForUpdateByTokenHash(String tokenHash) {
        return authActionTokenRepository.findForUpdateByTokenHash(tokenHash);
    }
}
