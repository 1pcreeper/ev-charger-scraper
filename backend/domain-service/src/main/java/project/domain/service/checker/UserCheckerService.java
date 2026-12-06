package project.domain.service.checker;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.domain.model.exception.EntityAlreadyExistsException;
import project.domain.service.manager.UserManagerService;

@Service
public class UserCheckerService {
    private final UserManagerService userManagerService;

    @Autowired
    public UserCheckerService(UserManagerService userManagerService) {
        this.userManagerService = userManagerService;
    }

    public void checkNameAvailable(String name, Long currentUserId) {
        userManagerService.findByName(name)
                .filter(existing -> !existing.getId().equals(currentUserId))
                .ifPresent(existing -> {
                    throw new EntityAlreadyExistsException("User already exists by name: " + name);
                });
    }
}
