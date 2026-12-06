package project.domain.service.auth;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import project.domain.service.manager.UserManagerService;

@Service
public class UserDetailsAuthService implements UserDetailsService {
    private final UserManagerService userManagerService;

    @Autowired
    public UserDetailsAuthService(UserManagerService userManagerService) {
        this.userManagerService = userManagerService;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        try {
            Long userId = Long.valueOf(username);
            return userManagerService.findManagedById(userId);
        } catch (NumberFormatException exception) {
            throw new UsernameNotFoundException("Invalid credentials", exception);
        }
    }
}
