# Backend Caching Guidelines

The template uses **Caffeine through Spring Cache** by default. PostgreSQL remains authoritative, and every cached value must be reconstructible from its loader. Applications can replace the `CacheManager` with Redis without changing domain cache services or managers.

## 1. Default architecture

```text
Read-only principal workflow
        |
        v
UserManagerService
        |
        v
UserCacheService
        |
        v
AbstractCacheBaseService
        |
        v
TransactionAwareCacheManagerProxy
        |
        v
CaffeineCacheManager (`users` region)
        |
        v
PostgreSQL loader on a cache miss
```

Caffeine is local to one application process. It is appropriate for the default single-instance monolith template. **When running multiple instances, switch to shared Redis or accept explicitly documented per-instance staleness.** Do not add separate `ConcurrentHashMap` or static DTO caches around the same data.

The cache is an accelerator, never an authority:

- loader failures propagate as their original business exceptions;
- cache-access failures fall back to the authoritative loader;
- negative results and null values are not cached;
- every region has a finite TTL and bounded size;
- cache deletion never deletes database data.

## 2. Dependencies and configuration

`pom.xml` carries Spring Boot-managed dependencies:

- `spring-boot-starter-cache`
- `com.github.ben-manes.caffeine:caffeine`

`config.CacheConfig` defines the only primary `CacheManager`. It uses bounded Caffeine caches, records statistics, disables null values, and wraps the native manager in `TransactionAwareCacheManagerProxy`.

Environment settings:

| Variable | Default | Purpose |
|---|---|---|
| `DOMAIN_SERVICE_CACHE_MAXIMUM_SIZE` | `10000` | Maximum entries per Caffeine cache region |
| `DOMAIN_SERVICE_CACHE_EXPIRE_AFTER_WRITE` | `30m` | Entry lifetime after a write |

Keep one application-wide cache manager. Additional cache regions use the same configuration and `AbstractCacheBaseService`; do not create independent managers inside domain services.

**The transaction-aware proxy is mandatory.** Database mutations execute first, and cache puts/evictions apply only after a successful commit. A rolled-back transaction must not publish its cached value.

## 3. Cache service pattern

Create one thin subclass per region in `service.cache`:

```java
@Service
public class UserCacheService extends AbstractCacheBaseService<UserCacheDTO> {

    @Autowired
    public UserCacheService(CacheManager cacheManager) {
        super("users", UserCacheDTO.class, cacheManager);
    }
}
```

`AbstractCacheBaseService` provides:

- `findByIdOrLoad` and `findByKeyOrLoad` for self-populating reads;
- `save` for write-through snapshots;
- `delete` for key eviction;
- `clear` for administrative/test tooling only;
- loader-exception unwrapping and cache-failure fallback.

Use stable IDs or UIDs as keys. Do not use request objects or their `hashCode()` as cache keys. `Cache.get(key, loader)` supplies provider-level atomic loading within one Caffeine process; it is not distributed coordination across multiple application instances.

## 4. User cache contract

`UserCacheDTO` is a serializable snapshot containing:

- `id`, `version`, and `name`;
- `active` and `roles`;
- `createdAt` and `updatedAt`.

It deliberately contains **no password, password hash, token, session credential, or JPA relationship**. Never expose cache DTOs directly as API responses or log their contents.

`UserManagerService` synchronizes the `users` region:

- `findById` uses `findByIdOrLoad` and returns a detached, read-only user principal;
- `findByName` queries PostgreSQL and populates the ID-keyed snapshot;
- `findManagedById` bypasses reconstruction and returns the persistence-backed entity;
- `save`, `saveAndFlush`, and `saveAll` write the database before updating the cache;
- `delete`, `deleteById`, `deleteAllByIds`, and `deleteAll(List<User>)` evict affected IDs;
- the reserved root bootstrap mutation evicts ID `0`.

### Managed entities versus cached principals

A cache DTO is not a JPA entity. Rehydrating it does not restore managed persistence state, auditors, password hashes, or relationships.

Therefore:

1. Use `findById` only for read-only principals and views that need the cached snapshot.
2. Use `findManagedById` for credential verification and every read-check-modify-save workflow.
3. Keep `UserDetailsAuthService`, password changes, account closure, and user updates on the managed path.
4. Never add a password hash to a cache DTO merely to make entity reconstruction easier.
5. Preserve `version` in snapshots, but do not treat its presence as permission to use a detached cached principal for writes.

`SessionAuthService` uses cached user snapshots for current role/account checks after validating the persisted session. Role/account mutations performed through `UserManagerService` update the snapshot after commit. Direct repository mutations bypass this contract and must not be introduced into application workflows.

## 5. Eviction and freshness rules

| Cache | Key | TTL | Synchronization |
|---|---|---:|---|
| `users` | Numeric user ID | 30 minutes by default | Write-through save; eviction on every delete path |

- Update or evict every cache entry affected by a custom modifying query.
- Prefer eviction when a complete post-mutation snapshot cannot be constructed safely.
- Keep TTLs short for data whose stale value would create security or business risk.
- Multiple application instances do not share Caffeine invalidation; use Redis when immediate cross-instance coherence is required.
- Finite TTL bounds accidental staleness but does not replace correct invalidation.
- `clear()` must not become a routine request-path operation.

## 6. Switching to Redis

Domain cache services and managers should remain unchanged during a Redis migration.

1. Add `spring-boot-starter-data-redis` and externalize host, port, password, timeout, and database-index settings with `DOMAIN_SERVICE_*` variables.
2. Replace the Caffeine `CacheManager` bean in `CacheConfig` with one primary `RedisCacheManager`. Caffeine dependencies may then be removed if unused elsewhere.
3. Retain `TransactionAwareCacheManagerProxy` around the native Redis manager.
4. Configure String keys, JSON values, disabled null caching, finite default/per-region TTLs, and an application-scoped prefix such as `domain:{applicationName}:{cacheName}:`.
5. Verify JSON round trips for every cache DTO. `UserCacheDTO` is already serializable and contains no JPA entity types or password material.
6. Test Redis outage fallback, restart/repopulation, transaction rollback, invalidation, and two application instances observing coherent updates.
7. After an incompatible serialized DTO change, bump the region name, such as `users` to `users-v2`, in the same deployment.

Do not run Caffeine and Redis as independent tiers for the same entity. Select one backing manager so freshness and invalidation semantics remain understandable.

## 7. Failure policy

On a cache lookup/access failure:

1. Log cache region and key context without logging sensitive values.
2. Invoke the authoritative loader.
3. Return its result normally.
4. Do not translate a cache connection failure into not-found or validation errors.

A loader exception is not a cache failure. `ResourceNotFoundException` and other runtime business exceptions must propagate unchanged.

After commit, a failed cache write or eviction cannot roll back PostgreSQL. Log and monitor it; retry/reconcile where freshness is critical. Never silently accept permanent cache fallback in deployment health checks.

## 8. Verification checklist

- [ ] A cache miss loads once and populates the region; a hit avoids the repository.
- [ ] Cache DTOs contain no password hashes, tokens, entities, or lazy relationship graphs.
- [ ] Credential checks and mutations use managed database entities.
- [ ] Create, update, bulk save, single delete, and bulk delete synchronize affected keys.
- [ ] Rolled-back database transactions produce no cache mutation.
- [ ] Loader business exceptions propagate unchanged; null/not-found results are not cached.
- [ ] Cache failures degrade to database reads and remain observable in logs.
- [ ] Multi-instance deployments use shared Redis or have an explicit per-instance staleness contract.
- [ ] Redis serialization and outage tests are added before switching providers.

The current suite includes `UserManagerServiceTest` for repository-hit avoidance and password exclusion, plus `AuthFlowIntegrationTest` coverage showing that a role mutation through the manager is reflected in cached authorization state.
