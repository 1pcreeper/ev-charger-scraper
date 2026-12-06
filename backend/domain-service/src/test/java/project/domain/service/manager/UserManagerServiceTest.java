package project.domain.service.manager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import project.domain.model.entity.User;
import project.domain.model.entity.enums.UserRole;
import project.domain.repository.UserRepository;
import project.domain.service.cache.UserCacheService;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserManagerServiceTest {
    @Mock
    private UserRepository userRepository;

    private UserManagerService userManagerService;

    @BeforeEach
    void setUp() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager();
        UserCacheService cacheService = new UserCacheService(cacheManager);
        userManagerService = new UserManagerService(userRepository, cacheService);
    }

    @Test
    void cachedUserReadAvoidsRepeatedRepositoryLookupWithoutCachingPassword() {
        User stored = User.builder()
                .name("cached.user")
                .password("password-hash")
                .active(true)
                .roles(Set.of(UserRole.USER))
                .build();
        stored.setId(7L);
        stored.setVersion(3L);
        stored.setCreatedAt(Instant.now());
        when(userRepository.findById(7L)).thenReturn(Optional.of(stored));

        User first = userManagerService.findById(7L);
        User second = userManagerService.findById(7L);

        verify(userRepository, times(1)).findById(7L);
        assertThat(first).isNotSameAs(second);
        assertThat(first.getName()).isEqualTo("cached.user");
        assertThat(first.getVersion()).isEqualTo(3L);
        assertThat(first.getRoles()).containsExactly(UserRole.USER);
        assertThat(first.getPassword()).isNull();
    }
}
