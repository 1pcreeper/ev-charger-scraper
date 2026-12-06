package project.domain.service.auth;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import project.domain.model.dto.request.PasswordChangeRequestDTO;
import project.domain.model.dto.request.PasswordResetRequestDTO;
import project.domain.model.entity.AuthActionToken;
import project.domain.model.entity.User;
import project.domain.model.entity.UserSecurity;
import project.domain.model.entity.enums.ActionTokenPurpose;
import project.domain.service.checker.AccountCheckerService;
import project.domain.service.manager.UserManagerService;
import project.domain.service.manager.UserSecurityManagerService;

import java.time.Clock;

@Service
public class PasswordAuthService {
    private final UserManagerService userManagerService;
    private final UserSecurityManagerService userSecurityManagerService;
    private final AccountCheckerService accountCheckerService;
    private final ActionTokenAuthService actionTokenAuthService;
    private final SessionAuthService sessionAuthService;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Autowired
    public PasswordAuthService(
            UserManagerService userManagerService,
            UserSecurityManagerService userSecurityManagerService,
            AccountCheckerService accountCheckerService,
            ActionTokenAuthService actionTokenAuthService,
            SessionAuthService sessionAuthService,
            PasswordEncoder passwordEncoder,
            Clock clock
    ) {
        this.userManagerService = userManagerService;
        this.userSecurityManagerService = userSecurityManagerService;
        this.accountCheckerService = accountCheckerService;
        this.actionTokenAuthService = actionTokenAuthService;
        this.sessionAuthService = sessionAuthService;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional
    public void changePassword(Long userId, PasswordChangeRequestDTO requestDto) {
        User user = userManagerService.findManagedById(userId);
        accountCheckerService.checkCurrentPassword(user, requestDto.getCurrentPassword());
        updatePassword(user, requestDto.getNewPassword());
    }

    @Transactional
    public void resetPassword(PasswordResetRequestDTO requestDto) {
        AuthActionToken token = actionTokenAuthService.requireUsable(
                requestDto.getToken(),
                ActionTokenPurpose.PASSWORD_RESET
        );
        actionTokenAuthService.consume(token);
        updatePassword(token.getUser(), requestDto.getNewPassword());
    }

    @Transactional
    public void replacePassword(Long userId, String newPassword) {
        updatePassword(userManagerService.findManagedById(userId), newPassword);
    }

    private void updatePassword(User user, String newPassword) {
        accountCheckerService.checkNewPassword(newPassword);
        user.setPassword(passwordEncoder.encode(newPassword));
        userManagerService.save(user);

        UserSecurity security = userSecurityManagerService.findByUserId(user.getId())
                .orElseGet(() -> UserSecurity.builder().user(user).build());
        security.setPasswordChangedAt(clock.instant());
        userSecurityManagerService.save(security);

        sessionAuthService.revokeAllForUser(user.getId());
        actionTokenAuthService.revokeAllForUser(user.getId());
    }
}
