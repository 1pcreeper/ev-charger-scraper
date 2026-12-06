package project.domain.service.cache;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import project.domain.model.dto.objects.HaZoneDTO;
import project.domain.service.base.AbstractCacheBaseService;

import java.util.List;

@Service
public class EvBoyHaZoneCacheService extends AbstractCacheBaseService<List<HaZoneDTO>> {
    public static final String ALL_ACTIVE_KEY = "all_active";

    @Autowired
    @SuppressWarnings("unchecked")
    public EvBoyHaZoneCacheService(CacheManager cacheManager) {
        super("ha-zones", (Class<List<HaZoneDTO>>) (Class<?>) List.class, cacheManager);
    }
}
