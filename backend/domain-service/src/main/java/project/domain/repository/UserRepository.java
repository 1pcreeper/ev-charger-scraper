package project.domain.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import project.domain.model.entity.User;
import project.domain.repository.base.AbstractBaseRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends AbstractBaseRepository<User, Long> {
    Optional<User> findByName(String name);

    boolean existsByName(String name);

    Page<User> findByNameContaining(String partialName, Pageable pageable);

    List<User> findByNameContaining(String partialName);

    @Modifying
    @Query(value = "INSERT INTO users (id, version, name, password, active, created_at) "
            + "VALUES (0, 0, :name, :password, TRUE, CURRENT_TIMESTAMP)", nativeQuery = true)
    void insertRoot(@Param("name") String name, @Param("password") String password);

    @Modifying
    @Query(value = "INSERT INTO user_roles (user_id, role) VALUES (0, 'ADMIN')", nativeQuery = true)
    void insertRootAdminRole();
}
