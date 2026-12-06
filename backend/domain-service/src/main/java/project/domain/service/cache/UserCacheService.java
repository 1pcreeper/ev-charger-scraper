package project.domain.service.cache;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import project.domain.model.dto.cache.UserCacheDTO;
import project.domain.service.base.AbstractCacheBaseService;

@Service
public class UserCacheService extends AbstractCacheBaseService<UserCacheDTO> {

    @Autowired
    public UserCacheService(CacheManager cacheManager) {
        super("users", UserCacheDTO.class, cacheManager);
    }
}
