package project.domain.service.manager;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.domain.model.entity.AuthSession;
import project.domain.repository.AuthSessionRepository;
import project.domain.service.base.AbstractBaseService;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthSessionManagerService extends AbstractBaseService<AuthSession, Long> {
    private final AuthSessionRepository authSessionRepository;

    @Autowired
    public AuthSessionManagerService(AuthSessionRepository authSessionRepository) {
        super(authSessionRepository, "AuthSession");
        this.authSessionRepository = authSessionRepository;
    }

    public Optional<AuthSession> findBySessionUid(UUID sessionUid) {
        return authSessionRepository.findBySessionUid(sessionUid);
    }

    public Optional<AuthSession> findForUpdateBySessionUid(UUID sessionUid) {
        return authSessionRepository.findForUpdateBySessionUid(sessionUid);
    }

    public List<AuthSession> findActiveByUserId(Long userId) {
        return authSessionRepository.findByUser_IdAndRevokedAtIsNull(userId);
    }
}
