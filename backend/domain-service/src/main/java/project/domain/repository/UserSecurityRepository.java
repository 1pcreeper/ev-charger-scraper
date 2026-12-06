package project.domain.repository;

import project.domain.model.entity.UserSecurity;
import project.domain.repository.base.AbstractBaseRepository;

import java.util.Optional;

public interface UserSecurityRepository extends AbstractBaseRepository<UserSecurity, Long> {
    Optional<UserSecurity> findByUser_Id(Long userId);
}
