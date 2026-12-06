package project.domain.service.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import project.domain.model.entity.User;
import project.domain.model.entity.enums.UserRole;
import project.domain.properties.PredefinedUsersProperties;
import project.domain.service.checker.AccountCheckerService;
import project.domain.service.manager.UserManagerService;

import java.util.Set;

@Service
@Slf4j
@ConditionalOnProperty(
        prefix = "bootstrap.predefined-users",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class PredefinedUserService {
    private final PredefinedUsersProperties properties;
    private final UserManagerService userManagerService;
    private final AccountCheckerService accountCheckerService;
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public PredefinedUserService(
            PredefinedUsersProperties properties,
            UserManagerService userManagerService,
            AccountCheckerService accountCheckerService,
            PasswordEncoder passwordEncoder
    ) {
        this.properties = properties;
        this.userManagerService = userManagerService;
        this.accountCheckerService = accountCheckerService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void initialize() {
        ensureAccount("icharge_admin", properties.getAdminPassword(), Set.of(UserRole.ADMIN, UserRole.USER));
        ensureAccount("icharge_staff", properties.getStaffPassword(), Set.of(UserRole.USER));
        ensureAccount("icharge_boss", properties.getBossPassword(), Set.of(UserRole.USER));
    }

    private void ensureAccount(String username, String rawPassword, Set<UserRole> roles) {
        if (!StringUtils.hasText(rawPassword)) {
            log.debug("Skipping predefined account {} because no bootstrap password is configured", username);
            return;
        }
        if (userManagerService.existsByName(username)) {
            return;
        }
        accountCheckerService.checkNewPassword(rawPassword);
        User user = User.builder()
                .name(username)
                .password(passwordEncoder.encode(rawPassword))
                .active(true)
                .roles(roles)
                .build();
        userManagerService.save(user);
        log.info("Initialized predefined account {} with roles={}", username, roles);
    }
}
