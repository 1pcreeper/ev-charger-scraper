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
import project.domain.properties.RootUserProperties;
import project.domain.service.auth.SessionAuthService;
import project.domain.service.manager.UserManagerService;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Service
@Slf4j
@ConditionalOnProperty(prefix = "bootstrap.root", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RootUserService {
    public static final long ROOT_USER_ID = 0L;
    public static final String ROOT_USERNAME = "root";

    private final RootUserProperties properties;
    private final UserManagerService userManagerService;
    private final SessionAuthService sessionAuthService;
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public RootUserService(
            RootUserProperties properties,
            UserManagerService userManagerService,
            SessionAuthService sessionAuthService,
            PasswordEncoder passwordEncoder
    ) {
        this.properties = properties;
        this.userManagerService = userManagerService;
        this.sessionAuthService = sessionAuthService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void initialize() {
        User root = userManagerService.findOptionalById(ROOT_USER_ID).orElse(null);
        if (root == null) {
            createRoot();
            return;
        }
        if (!ROOT_USERNAME.equals(root.getName())) {
            throw new IllegalStateException("User ID 0 is reserved for the root administrator");
        }

        boolean changed = false;
        if (!root.isActive()) {
            root.setActive(true);
            changed = true;
        }
        if (!root.getRoles().contains(UserRole.ADMIN)) {
            Set<UserRole> roles = new HashSet<>(root.getRoles());
            roles.add(UserRole.ADMIN);
            root.setRoles(roles);
            changed = true;
        }
        if (StringUtils.hasText(properties.getPassword())
                && !passwordEncoder.matches(properties.getPassword(), root.getPassword())) {
            root.setPassword(passwordEncoder.encode(properties.getPassword()));
            sessionAuthService.revokeAllForUser(ROOT_USER_ID);
            changed = true;
        }
        if (changed) {
            userManagerService.saveAndFlush(root);
        }
        log.info("Root administrator verified with id={}", ROOT_USER_ID);
    }

    private void createRoot() {
        userManagerService.findByName(ROOT_USERNAME).ifPresent(existing -> {
            throw new IllegalStateException("The root username already belongs to a nonzero user ID");
        });
        boolean generatedPassword = !StringUtils.hasText(properties.getPassword());
        String initialPassword = generatedPassword
                ? UUID.randomUUID() + UUID.randomUUID().toString()
                : properties.getPassword();
        userManagerService.createRoot(ROOT_USERNAME, passwordEncoder.encode(initialPassword));
        if (generatedPassword) {
            log.warn("Root administrator created with an unannounced random password; "
                    + "configure DOMAIN_SERVICE_ROOT_PASSWORD to establish a login password");
        } else {
            log.info("Root administrator created with id={}", ROOT_USER_ID);
        }
    }
}
