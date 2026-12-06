package project.domain.service.base;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import java.util.function.Supplier;

@Slf4j
public abstract class AbstractCacheBaseService<C> {
    private final String cacheKey;
    private final Class<C> cacheClass;
    private final Cache cache;

    protected AbstractCacheBaseService(String cacheKey, Class<C> cacheClass, CacheManager cacheManager) {
        this.cacheKey = cacheKey;
        this.cacheClass = cacheClass;
        this.cache = cacheManager.getCache(cacheKey);
    }

    public C save(Long id, C cacheDTO) {
        return save((Object) id, cacheDTO);
    }

    public C save(Object key, C cacheDTO) {
        if (cache != null && key != null && cacheDTO != null) {
            try {
                cache.put(key, cacheDTO);
            } catch (Exception e) {
                log.warn("Cache access failed; skipping cache put for {}:{}", cacheKey, key);
            }
        }
        return cacheDTO;
    }

    // Thread-safe self-populating loader pattern
    public C findByIdOrLoad(Long id, Supplier<C> databaseLoader) {
        return findByKeyOrLoad((Object) id, databaseLoader);
    }

    public C findByKeyOrLoad(Object key, Supplier<C> loader) {
        if (cache == null || key == null) return loader.get();

        // Native Spring Cache provider lock (prevents database/network stampede)
        try {
            return cache.get(key, loader::get);
        } catch (Cache.ValueRetrievalException e) {
            // Propagate the original business exception (e.g. ResourceNotFoundException),
            // not Spring's retrieval wrapper.
            if (e.getCause() instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw e;
        } catch (Exception e) {
            log.warn("Cache access failed; falling back to the database loader for {}:{}", cacheKey, key);
            return loader.get();
        }
    }

    public void delete(Long id) {
        delete((Object) id);
    }

    public void delete(Object key) {
        if (cache != null && key != null) {
            try {
                cache.evict(key);
            } catch (Exception e) {
                log.warn("Cache access failed; skipping cache evict for {}:{}", cacheKey, key);
            }
        }
    }

    public void clear() {
        if (cache != null) {
            try {
                cache.clear();
            } catch (Exception e) {
                log.warn("Cache access failed; skipping cache clear for {}", cacheKey);
            }
        }
    }
}
