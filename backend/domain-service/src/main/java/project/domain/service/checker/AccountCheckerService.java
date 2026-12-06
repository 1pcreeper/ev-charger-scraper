package project.domain.service.checker;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import project.domain.model.entity.User;
import project.domain.model.entity.UserSecurity;
import project.domain.model.exception.PropertyInvalidException;

import java.nio.charset.StandardCharsets;

@Service
public class AccountCheckerService {
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public AccountCheckerService(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    public void checkUsableAccount(User user, UserSecurity security) {
        if (user == null || !user.isActive() || (security != null && security.getClosedAt() != null)) {
            throw new BadCredentialsException("Invalid credentials");
        }
    }

    public void checkCurrentPassword(User user, String password) {
        if (password == null || !passwordEncoder.matches(password, user.getPassword())) {
            throw new BadCredentialsException("Invalid credentials");
        }
    }

    public void checkNewPassword(String password) {
        if (password == null
                || password.length() < 9
                || password.length() > 128
                || password.getBytes(StandardCharsets.UTF_8).length > 72
                || !password.matches("(?s)(?=.*[a-z])(?=.*[A-Z]).*")) {
            throw new PropertyInvalidException(
                    "Password must be 9-128 characters, contain uppercase/lowercase letters, "
                            + "and fit within 72 UTF-8 bytes"
            );
        }
    }
}
