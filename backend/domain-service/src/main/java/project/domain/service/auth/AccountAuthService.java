package project.domain.service.auth;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import project.domain.model.dto.request.AccountCloseRequestDTO;
import project.domain.model.entity.User;
import project.domain.model.entity.UserSecurity;
import project.domain.service.checker.AccountCheckerService;
import project.domain.service.manager.UserManagerService;
import project.domain.service.manager.UserSecurityManagerService;

import java.time.Clock;

@Service
public class AccountAuthService {
    private final UserManagerService userManagerService;
    private final UserSecurityManagerService userSecurityManagerService;
    private final AccountCheckerService accountCheckerService;
    private final SessionAuthService sessionAuthService;
    private final ActionTokenAuthService actionTokenAuthService;
    private final Clock clock;

    @Autowired
    public AccountAuthService(
            UserManagerService userManagerService,
            UserSecurityManagerService userSecurityManagerService,
            AccountCheckerService accountCheckerService,
            SessionAuthService sessionAuthService,
            ActionTokenAuthService actionTokenAuthService,
            Clock clock
    ) {
        this.userManagerService = userManagerService;
        this.userSecurityManagerService = userSecurityManagerService;
        this.accountCheckerService = accountCheckerService;
        this.sessionAuthService = sessionAuthService;
        this.actionTokenAuthService = actionTokenAuthService;
        this.clock = clock;
    }

    @Transactional
    public void closeAccount(Long userId, AccountCloseRequestDTO requestDto) {
        User user = userManagerService.findManagedById(userId);
        accountCheckerService.checkCurrentPassword(user, requestDto.getCurrentPassword());
        UserSecurity security = userSecurityManagerService.findByUserId(userId)
                .orElseGet(() -> UserSecurity.builder().user(user).build());
        security.setClosedAt(clock.instant());
        userSecurityManagerService.save(security);
        user.setActive(false);
        userManagerService.save(user);
        sessionAuthService.revokeAllForUser(userId);
        actionTokenAuthService.revokeAllForUser(userId);
    }
}
