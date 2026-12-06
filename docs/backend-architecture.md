# Backend Layered Architecture

This document defines package boundaries and request flow for `backend/domain-service`. Coding details and specialized infrastructure rules live in the topic guides indexed by [Documentation Home](README.md).

## 1. Technical baseline

- Java 23 and Maven Wrapper (`mvnw` / `mvnw.cmd`)
- Spring Boot 3.5.7
- Spring MVC, Spring Data JPA, Jakarta Validation, and Spring Security
- Spring AOP service logging and Spring Cloud OpenFeign
- Spring Cache with transaction-aware Caffeine by default; Redis can replace the provider
- PostgreSQL and Liquibase
- Lombok for model boilerplate and logging
- JJWT for bearer-token generation and validation

The root package is `project.domain`. The HTTP context path is supplied through configuration. Keep framework setup in configuration classes rather than repeating it in endpoint code.

## 2. Standard request flow

```text
HTTP request
    |
    v
Controller (`controller.common...`)
    |
    v
Common Service (`service.common`)
    |-------------------------------|
    |                               |
    v                               v
Checker Service                  Manager Service
(`service.checker`, as needed)   (`service.manager`)
    |                               |
    |                               v
    |                          Repository (`repository`)
    |                               |
    |                               v
    |                          PostgreSQL
    |
    v
Mapper (`mapper`)
    |
    v
Response DTO -> APIBaseResponseDTO
```

Failures use the established exception path through `GlobalExceptionAdvice` or the JSON security error handler.

The **common service owns the use case**. Controllers adapt HTTP, managers adapt persistence, and mappers isolate API models from entities. Checker services hold reusable or non-trivial business validation; do not create a checker for a single trivial null check.

## 3. Dependency rules

| Component | May depend on | Must not depend on | Primary responsibility |
|---|---|---|---|
| Controller | Its orchestrating common/auth service and framework HTTP/security annotations | Repository, manager, mapper, entity persistence, JWT implementation | Bind requests, declare access, delegate, package responses |
| Common service | Managers, checkers, mappers, security/integration adapters | Controllers, direct repository access in the standard pattern | Orchestrate one use case and its transaction boundary |
| Checker service | Manager read/query methods; repositories only for specialized validation queries | Controllers, common services, all write operations | Assert business rules; return normally or throw |
| Manager service | Its entity repository, `AbstractBaseService`, and its domain cache service | Controllers, common services, mappers, unrelated domain services | Entity lookup, query, persistence, and cache coordination |
| Repository | Spring Data repository abstractions | Services, controllers, DTO mapping | Declare persistence queries |
| Mapper | DTOs, entities, small infrastructure components such as `PasswordEncoder` | Repositories, common services, controllers | Translate between entity and DTO representations |
| Entity | Base entity classes, enums, JPA annotations | Services, repositories, request/response DTOs | Model persisted state and tightly related domain behavior |

Dependencies must point downward. A lower layer must not call a higher layer to complete its work. Authentication endpoints may inject their dedicated `service.auth` orchestrators; this is the security-specific equivalent of the common-service boundary, not permission to move authentication mechanics into ordinary controllers.

## 4. Layer specifications

### Controllers

Controllers live below `controller.common`, with a subpackage for a clear API area such as `admin`, `auth`, or `file`.

1. Use `@RestController`, a class-level `@RequestMapping`, and an explicit `@Autowired` constructor.
2. Inject the service that owns the endpoint workflow, not a repository or manager for convenience.
3. Use `@Valid` on request bodies and validated parameters.
4. Keep request mapping, access-control declarations, cookie/header handling where applicable, and response packaging at this boundary.
5. Return `ResponseEntity<APIBaseResponseDTO<T>>`; use `PaginationBaseResponseDTO<T>` as the nested data type for pages.
6. Do not place credential verification, token creation, uniqueness checks, entity mutation, or mapping workflows in a controller.

A standard controller method is normally one delegation plus response construction. Conditional business logic belongs in a service. Role annotations and public-route rules follow [Backend Security Guidelines](backend-security-guidelines.md).

### Common services

Common services are named `<Domain>Service` and placed in `service.common`.

1. Give each public method one clear use case.
2. Retrieve and persist entities through managers, not repositories.
3. Delegate reusable business assertions to checkers when warranted.
4. Use mappers to construct entities and response DTOs.
5. Put `@Transactional` on state-changing use cases; use read-only transactions when a consistent persistence context is required.
6. Return DTOs or domain values, never `ResponseEntity`, servlet objects, or HTTP headers.
7. Convert an empty required lookup into `ResourceNotFoundException` when the manager exposes an `Optional`.

A typical write workflow is:

```text
validate request business rules
    -> load existing entity when updating
    -> validate entity state and actor permissions
    -> map or apply changes
    -> save through manager
    -> map to response DTO
```

### Checker services

Checkers are named `<Domain>CheckerService` and placed in `service.checker`. Standard method names include `checkXxxIsActive`, `checkCreateRequest`, and `checkUpdateRequest`.

**Checkers may inject manager services and use them for validation logic.** This is the preferred way to load entities, test existence, inspect current state, or compose repository-backed queries without duplicating data access:

```text
CheckerService -> ManagerService read/query method -> Repository
```

A checker remains read-only:

- it may call manager lookup, existence, count, and query methods;
- it may combine results from multiple reads to assert an invariant;
- it must never call `save`, `saveAll`, any delete variant, or a custom mutating query;
- it must not depend on a common service/controller or orchestrate the endpoint workflow.

Successful validation returns normally; failed validation throws the appropriate existing exception.

### Manager services

Managers extend `AbstractBaseService<Entity, ID>` and add entity-specific data operations. A plain manager depends only on its repository; a cache-aware manager may additionally depend on its own domain cache service as the explicit infrastructure exception.

`AbstractBaseService` supplies standard lookup, paginated lookup, save, delete, and count operations. Reuse them rather than duplicating signatures without new behavior. Its base constructor requires the repository and entity display name:

```java
@Service
public class UserManagerService extends AbstractBaseService<User, Long> {

    private final UserRepository userRepository;

    @Autowired
    public UserManagerService(UserRepository userRepository) {
        super(userRepository, "User");
        this.userRepository = userRepository;
    }

    public Optional<User> findByName(String name) {
        return userRepository.findByName(name);
    }
}
```

Use `Optional` when absence is normal and the caller decides its meaning. Use inherited `findById` when absence must immediately produce the standard not-found error. Cache synchronization and managed-entity restrictions are owned by [Backend Caching Guidelines](backend-caching-guidelines.md).

### Repositories

Repositories extend `AbstractBaseRepository<Entity, ID>`, which extends `JpaRepository` and is marked `@NoRepositoryBean`.

- Prefer derived Spring Data query names while they remain readable.
- Use `@Query` for queries that cannot be expressed clearly by derivation, with explicit `@Param` bindings.
- Return `Page<T>` for paginated queries and `Optional<T>` for zero-or-one results.
- Keep DTO construction and business decisions out of repositories.
- Ensure derived queries and JPQL use Java entity property names, not database column names.

### Mappers and models

Mappers are hand-written Spring `@Component` classes in `mapper`; the project does not use MapStruct. Common services own mapping workflows, and `PaginationMapper` maps Spring Data pages with an entity-mapper method reference.

Model packages have distinct contracts:

- `model.dto.request`: validated client input;
- `model.dto.response`: endpoint output;
- `model.dto.objects`: reusable object DTOs;
- `model.dto.cache`: provider-neutral serializable cache snapshots;
- `model.dto.base.response`: API and pagination envelopes;
- `model.bo`: internal workflow state or computed values that are neither entities nor transport DTOs;
- `model.entity`: JPA entities, with base classes and enums in their respective subpackages.

Do not reuse request DTOs as responses merely because their first versions look similar. Do not expose password hashes, lazy entity graphs, or internal persistence details through API responses. Detailed mapping, DTO, and Lombok rules are in [Backend Coding Guidelines](backend-coding-guidelines.md); native enum mappings are in [Backend Database Guidelines](backend-database-guidelines.md).

### Authentication and integration adapters

- Authentication workflows and adapters belong in `service.auth` and use `<Purpose>AuthService` names.
- `UserDetailsAuthService` only adapts user lookup to Spring Security; administrative CRUD stays in the ordinary user layers.
- Servlet security/request-tracing filters belong in `filter`; JSON security errors belong in `handler`.
- Feign interfaces belong in `client`; file inspection/object adapters belong in `service.storage`.
- Background synchronization/workers belong in `service.sync` or `service.worker` only when a real workflow needs them.

See the security and infrastructure guides for their complete contracts.

## 5. Package convention

```text
project.domain
├── advice                   # GlobalExceptionAdvice
├── aspect                   # Cross-cutting service logging
├── client                   # Feign interfaces
├── config                   # Spring and framework configuration
├── constant                 # Shared constants when needed
├── controller.common        # HTTP controllers, grouped by API area
├── filter                   # Security and request-tracing filters
├── handler                  # JSON security error handlers
├── mapper                   # Hand-written @Component mappers
├── model
│   ├── bo
│   ├── dto
│   │   ├── base.response
│   │   ├── cache
│   │   ├── objects
│   │   ├── request
│   │   └── response
│   ├── entity
│   │   ├── base
│   │   └── enums
│   └── exception
├── properties               # Typed environment-backed configuration
├── repository
│   └── base
├── runner                   # Application startup runners
├── service
│   ├── auth
│   ├── base
│   ├── cache
│   ├── checker
│   ├── common
│   ├── manager
│   ├── storage
│   ├── sync                 # Add only when needed
│   └── worker               # Add only when needed
└── util
```

The tree uses dotted notation for nested packages; for example, `controller.common.admin` means `controller/common/admin`. Keep the existing plural package name `model.dto.objects` consistently.

Optional packages are created only when real code needs them. Do not add service discovery, gRPC servers, or microservice-only settings solely to reproduce a different application topology.

## 6. Module adoption boundaries

| Area | Adoption rule |
|---|---|
| Cache | Use the shared bounded, transaction-aware Caffeine manager for a single instance; switch to shared Redis for multi-instance coherence |
| File assets/storage | The generic module may be disabled with `DOMAIN_SERVICE_FILE_STORAGE_ENABLED=false`; when enabled, preserve metadata authorization, content/size checks, opaque keys, and transaction-aware cleanup |
| Notification outbox | Add when delivery must survive process failures, with leasing, retry limits, deduplication, redaction, and concurrency tests |
| Profiles and policy consent | Add only with corresponding product or legal requirements |
| Product business domains | Add only with their real workflows and authorization rules; do not populate the generic template with speculative domain tables |
| Shared file storage | For multiple instances, use a shared adapter behind `FileStorageService` rather than instance-local disks |

Optional infrastructure is not complete until its runtime configuration, security behavior, failure handling, and verification contract are present.

## 7. Adding a new domain

For a domain named `Invoice`, add components in this order:

1. `Invoice` entity and required enums.
2. A Liquibase migration matching the entity mapping.
3. `InvoiceRepository` extending `AbstractBaseRepository`.
4. `InvoiceManagerService` extending `AbstractBaseService`.
5. Request, response, object, and cache DTOs only as needed.
6. `InvoiceMapper`, using `PaginationMapper` for pages.
7. `InvoiceCheckerService` only when business assertions warrant it.
8. `InvoiceService` to orchestrate use cases and transactions.
9. A focused controller below the appropriate `controller.common` subpackage.
10. Tests for success, validation, not-found behavior, authorization, and persistence mapping.

At each step, verify that dependencies still point downward and no standard endpoint skips directly from controller to repository or manager.

## 8. Architecture review checklist

- [ ] Each controller has one clear orchestrating service dependency and no business workflow.
- [ ] Writes are transactional at the use-case boundary.
- [ ] Common services use managers rather than repositories.
- [ ] Managers depend only on their repository, base service, and optional domain cache service.
- [ ] Checkers use manager reads for validation and never mutate.
- [ ] Request, response, object, cache, BO, and entity models remain distinct.
- [ ] Responses and pages follow the standard API contracts.
- [ ] Entity mappings, repository queries, and Liquibase schema agree.
- [ ] Authentication, caching, file storage, and client integration follow their topic guides.
- [ ] Optional infrastructure is enabled only with its complete runtime and verification contract.
