package project.domain.service.manager;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.domain.model.entity.UserSecurity;
import project.domain.repository.UserSecurityRepository;
import project.domain.service.base.AbstractBaseService;

import java.util.Optional;

@Service
public class UserSecurityManagerService extends AbstractBaseService<UserSecurity, Long> {
    private final UserSecurityRepository userSecurityRepository;

    @Autowired
    public UserSecurityManagerService(UserSecurityRepository userSecurityRepository) {
        super(userSecurityRepository, "UserSecurity");
        this.userSecurityRepository = userSecurityRepository;
    }

    public Optional<UserSecurity> findByUserId(Long userId) {
        return userSecurityRepository.findByUser_Id(userId);
    }
}
