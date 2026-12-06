package project.domain.service.manager;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import project.domain.model.dto.cache.UserCacheDTO;
import project.domain.model.entity.User;
import project.domain.repository.UserRepository;
import project.domain.service.base.AbstractBaseService;
import project.domain.service.cache.UserCacheService;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@Transactional
public class UserManagerService extends AbstractBaseService<User, Long> {
    private final UserRepository userRepository;
    private final UserCacheService userCacheService;

    @Autowired
    public UserManagerService(UserRepository userRepository, UserCacheService userCacheService) {
        super(userRepository, "User");
        this.userRepository = userRepository;
        this.userCacheService = userCacheService;
    }

    @Override
    @Transactional(readOnly = true)
    public User findById(Long id) {
        UserCacheDTO cacheDTO = userCacheService.findByIdOrLoad(id, () -> toCacheDTO(super.findById(id)));
        return toEntity(cacheDTO);
    }

    @Transactional(readOnly = true)
    public User findManagedById(Long id) {
        return super.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<User> findByName(String name) {
        Optional<User> user = userRepository.findByName(name);
        user.ifPresent(value -> userCacheService.save(value.getId(), toCacheDTO(value)));
        return user;
    }

    @Transactional(readOnly = true)
    public Optional<User> findOptionalById(Long id) {
        return userRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public boolean existsByName(String name) {
        return userRepository.existsByName(name);
    }

    @Transactional(readOnly = true)
    public Page<User> findByNameContaining(String partialName, Pageable pageable) {
        return userRepository.findByNameContaining(partialName, pageable);
    }

    @Transactional(readOnly = true)
    public List<User> findByNameContaining(String partialName) {
        return userRepository.findByNameContaining(partialName);
    }

    @Override
    public User save(User entity) {
        User saved = super.save(entity);
        userCacheService.save(saved.getId(), toCacheDTO(saved));
        return saved;
    }

    @Override
    public User saveAndFlush(User entity) {
        User saved = super.saveAndFlush(entity);
        userCacheService.save(saved.getId(), toCacheDTO(saved));
        return saved;
    }

    @Override
    public List<User> saveAll(Iterable<User> entities) {
        List<User> saved = super.saveAll(entities);
        saved.forEach(user -> userCacheService.save(user.getId(), toCacheDTO(user)));
        return saved;
    }

    @Override
    public void delete(User entity) {
        super.delete(entity);
        userCacheService.delete(entity.getId());
    }

    @Override
    public void deleteById(Long id) {
        super.deleteById(id);
        userCacheService.delete(id);
    }

    @Override
    public void deleteAllByIds(List<Long> ids) {
        super.deleteAllByIds(ids);
        ids.forEach(userCacheService::delete);
    }

    @Override
    public void deleteAll(List<User> entities) {
        super.deleteAll(entities);
        entities.forEach(user -> userCacheService.delete(user.getId()));
    }

    public void createRoot(String name, String encodedPassword) {
        userRepository.insertRoot(name, encodedPassword);
        userRepository.insertRootAdminRole();
        userCacheService.delete(0L);
    }

    private UserCacheDTO toCacheDTO(User user) {
        return UserCacheDTO.builder()
                .id(user.getId())
                .version(user.getVersion())
                .name(user.getName())
                .active(user.isActive())
                .roles(Set.copyOf(user.getRoles()))
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }

    private User toEntity(UserCacheDTO cacheDTO) {
        User user = User.builder()
                .name(cacheDTO.getName())
                .active(cacheDTO.isActive())
                .roles(new HashSet<>(cacheDTO.getRoles()))
                .build();
        user.setId(cacheDTO.getId());
        user.setVersion(cacheDTO.getVersion());
        user.setCreatedAt(cacheDTO.getCreatedAt());
        user.setUpdatedAt(cacheDTO.getUpdatedAt());
        return user;
    }
}
