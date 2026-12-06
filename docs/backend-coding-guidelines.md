# Backend Coding Guidelines

These conventions apply to `backend/domain-service`. They preserve the project's recognizable style while making endpoint behavior, dependencies, and data changes consistent.

## 1. General Java style

### Naming

| Element | Convention | Example |
|---|---|---|
| Package | Lowercase, singular where practical | `service.manager` |
| Class | `PascalCase` | `UserManagerService` |
| Method/field | `camelCase` | `findByNameContaining` |
| Constant | `UPPER_SNAKE_CASE`, exposed as `public static final String` for roles/service names | `DATE_FORMATTERS` |
| Enum constant | `UPPER_SNAKE_CASE` | `ADMIN` |
| Controller | `<Domain>Controller` | `UserController` |
| Common service | `<Domain>Service` | `UserService` |
| Manager | `<Entity>ManagerService` | `UserManagerService` |
| Checker | `<Entity>CheckerService` | `UserCheckerService` |
| Cache | `<Entity>CacheService` extending `AbstractCacheBaseService` | `UserCacheService` |
| Create request DTO | `<Domain>CreateRequestDTO` | `UserCreateRequestDTO` |
| Update request DTO | `<Domain>UpdateRequestDTO` | `UserUpdateRequestDTO` |
| Other request DTO | `<UseCase>RequestDTO` | `LoginRequestDTO` |
| Feign client | `<Target>Client` in `client` | `BillingClient` |
| Response DTO | `<Domain>PurposeResponseDTO` or `<Domain>ResponseDTO` | `LoginResponseDTO` |
| Object DTO | `<Domain>DTO` | `UserDTO` |
| Business object | `<Domain>BO` in `model.bo` | `UserAccessBO` |
| Entity | Bare domain noun | `User` |
| Configuration | `<Purpose>Config` | `CacheConfig` |
| Runner | `<Purpose>Runner` | `RootUserRunner` |
| Properties | `<Purpose>Properties` | `CorsProperties` |

Use `DTO` consistently in type names. Local variables may use `requestDto` or `requestDTO`, but choose one style within a class and keep related method signatures consistent. Prefer separate create/update request types when their required fields or patch semantics differ; a shared `<Domain>RequestDTO` is acceptable only when the contracts are genuinely identical.

Names must describe the actual property. Java fields, JPQL property references, DTO names, and database columns must tell the same domain story; `User.name`, `u.name`, and the `name` column are the reference alignment.

### Formatting

- Use four spaces for indentation, same-line opening braces, and eight-space continuation indentation for wrapped parameters or expressions.
- Keep one top-level public type per file, with the file name matching the type.
- Keep fields before constructors and constructors before methods.
- Declare injected dependencies as `private final` fields.
- Prefer explicit imports in new code; remove unused imports rather than adding more wildcard imports.
- Add blank lines between logical blocks, but do not pad methods with empty lines.
- Keep line length readable by wrapping parameters and chained calls consistently.

### Lombok and dependency injection

Use an **explicit `@Autowired` constructor** with `private final` fields for required dependencies, including single-constructor components. Do not use `@RequiredArgsConstructor` in new code. An explicit constructor is also required when passing dependencies to a superclass, as in manager and cache services.

Do not use field `@Autowired` in new components, and avoid mixing field and constructor injection in the same class.

Use Lombok for model boilerplate rather than dependency injection:

- Mutable DTOs and entities may use the established `@Data`, `@Builder`, `@NoArgsConstructor`, and `@AllArgsConstructor` combination when all four are needed.
- Entities also use `@Entity` and `@Table`; add `@EqualsAndHashCode(callSuper = true)` when subclass equality deliberately includes the base identity semantics.
- Use `@Builder.Default` for field initializers that builders must preserve.
- `@Getter` / `@Setter` remain appropriate for simple request DTOs that do not need builders.
- Use `@Slf4j` only in components that actually log.

Do not add Lombok solely to hide a constructor whose explicit form is clearer.

### Comments and dead code

Comments should explain a non-obvious constraint or decision, not narrate each statement. Remove commented-out implementations, placeholder comments, and unused dependencies when touching the relevant code. Utility methods may use Javadoc for parsing behavior, accepted formats, and exceptions.

Static utility classes should be `final` with a private constructor, following `EnumUtil`. Keep utilities stateless and domain-neutral; business rules belong in services or checkers.

## 2. Request validation and DTO design

Apply bean-validation annotations directly to request DTO fields and activate them with `@Valid` at controller boundaries.

```java
@Getter
@Setter
public class LoginRequestDTO {

    @NotEmpty(message = "Name must not be empty")
    private String name;

    @NotEmpty(message = "Password must not be empty")
    private String password;
}
```

Guidelines:

1. Use validation annotations for structural rules such as required values, size, and format.
2. Use services/checkers for rules requiring existing state or actor context. Checkers may inject manager services and use their lookup, existence, count, and query methods for validation logic; they must remain read-only.
3. Validate before encoding a password, saving an entity, or issuing a token.
4. Treat blank strings explicitly; `@NotEmpty` does not reject whitespace-only values.
5. Do not put `@Null` on response/object DTO fields merely to indicate server-managed data. Separate input and output contracts instead.
6. Do not expose JPA entities as general API responses. This avoids leaking internal fields and makes serialization independent of persistence mappings.

Mappers own field-by-field translation. When updating an entity, define whether each field is required, optional, or patchable; do not let accidental `null` handling decide the API semantics.

## 3. API responses and HTTP behavior

### Success envelope

`APIBaseResponseDTO<T>` is the standard response body:

```json
{
  "success": true,
  "message": "",
  "data": {}
}
```

Use `APIBaseResponseDTO.success(data)` rather than constructing success objects manually. Wrap the result in `ResponseEntity` at the controller boundary.

For a collection page, use:

```java
ResponseEntity<APIBaseResponseDTO<PaginationBaseResponseDTO<UserResponseDTO>>>
```

The page body contains `content`, `pageNumber`, `pageSize`, `totalPages`, and `totalElements`. Obtain it from `PaginationMapper.toDTO(page, mapper)`; never return a fabricated empty page as a completed endpoint.

**Pagination is mandatory whenever a collection's size is not guaranteed to remain small and bounded. If you are unsure how much data an endpoint may return, paginate it.** Do not return an unbounded `List` and slice it in memory. Accept `Pageable`, execute the page query in the repository, and map the resulting `Page<T>` with `PaginationMapper`. Only genuinely fixed/small sets, such as a short enum list, may use an unpaginated collection response.

The template defaults to 20 items per page and caps requested pages at 100 through `DOMAIN_SERVICE_PAGE_DEFAULT_SIZE` and `DOMAIN_SERVICE_PAGE_MAX_SIZE`. Choose lower limits for expensive response DTOs where needed.

### Status codes

- Use `200 OK` for normal reads, updates, and successful actions under the current API style.
- Use `201 Created` only when the API deliberately adopts creation semantics and applies them consistently.
- Do not use `202 Accepted` for a completed synchronous login; reserve it for work accepted for later processing.
- Let `GlobalExceptionAdvice` determine error status and body rather than catching exceptions in controllers.

Changing an existing status code or response envelope is an API contract change. Keep compatibility unless the task explicitly includes that migration.

## 4. Exceptions and error handling

Throw the existing unchecked domain exceptions with concise, actionable messages. Do not return `null` to signal a missing required entity or invalid input.

Current mappings in `GlobalExceptionAdvice` are:

| Exception | HTTP status | Intended use |
|---|---:|---|
| `EntityAlreadyExistsException` | `409 Conflict` | A uniqueness or already-exists rule fails |
| `PropertyInvalidException` | `400 Bad Request` | A property fails a business validation rule |
| `StateConflictException` | `409 Conflict` | The resource state does not permit the requested transition |
| `ResourceNotFoundException` / `EntityNotFoundException` / `NoResourceFoundException` | `404 Not Found` | A required resource or endpoint is absent |
| Bean/method validation, malformed JSON, and missing request inputs | `400 Bad Request` | Request structure or validation fails |
| `BadCredentialsException` / `AuthenticationException` | `401 Unauthorized` | Credentials, sessions, or action tokens are invalid |
| `AccessDeniedException` | `403 Forbidden` | An authenticated actor lacks permission |
| `DataIntegrityViolationException` / `ObjectOptimisticLockingFailureException` | `409 Conflict` | Persistence state conflicts with the requested change |
| `MaxUploadSizeExceededException` | `413 Payload Too Large` | Multipart input exceeds its configured limit |
| `HttpRequestMethodNotSupportedException` | `405 Method Not Allowed` | The route does not support the HTTP method |
| `HttpMediaTypeNotSupportedException` | `415 Unsupported Media Type` | The request media type is unsupported |
| `FeignException` | `502 Bad Gateway` | A downstream HTTP request fails; its body is not exposed |
| Other `Exception` | `500 Internal Server Error` | Unhandled failure fallback with a safe client message |

Preserve these semantics in new endpoints. Authentication entry points and access-denied handlers use the same response envelope as controller advice.

Additional rules:

- Use `orElseThrow` at the layer that knows whether absence is an error.
- Preserve the base service's standard not-found messages and entity display names.
- Do not catch an exception only to print it and continue.
- Log through the class logger, not `printStackTrace`, in new or refactored code.
- Avoid returning raw internal exception messages from the generic 500 handler in new error-contract work; use a safe client message and retain details in server logs.

## 5. Transactions and persistence

### Transaction boundaries

- Annotate state-changing common-service use cases with `@Transactional`.
- Keep the complete read-check-modify-save sequence in one transaction.
- Do not add class-level transactions to `AbstractBaseService`; its Javadoc explicitly leaves transaction policy to callers/subclasses.
- Use `readOnly = true` for read-only transactions where it provides a real benefit.
- Avoid calling another method on the same Spring bean and expecting a new proxy-based transaction to start.
- For cache-aware managers, use the shared transaction-aware Spring `CacheManager`. Caffeine is the default single-instance provider; switch to shared Redis when cross-instance coherence is required. Follow [Backend Caching Guidelines](backend-caching-guidelines.md) and do not introduce unrelated in-memory cache maps.

### Manager and repository practices

- Reuse inherited CRUD methods before adding custom manager methods.
- Keep managers free of uniqueness policy, permission decisions, and DTO mapping.
- Use `Pageable` and `Page<T>` for server-side pagination; do not load an unbounded list and page it in memory.
- Use `Optional<T>` for lookups where absence is a normal result.
- Ensure derived query names refer to entity property names.
- Use `@Param` names that match `@Query` placeholders exactly.
- Keep fetch strategies deliberate. Avoid serializing lazy relationships through response entities.

For optional JPQL filters, use the established null-or-match pattern and bind every parameter explicitly:

```java
@Query("SELECT u FROM User u " +
       "WHERE (:name IS NULL OR u.name = :name)")
Page<User> search(@Param("name") String name, Pageable pageable);
```

Apply the same pattern to each optional predicate. Validate sort/page parameters at the appropriate boundary and use a database-compatible null-parameter type when the persistence provider requires an explicit cast.

### Entity inheritance and equality

`AbstractPersistableEntity` owns `id`, optimistic-locking `version`, `Serializable`, and ID-based equality. Subclasses must not redeclare those fields.

`AbstractAuditableEntity` adds timestamps and `User` auditor references supported by `AuditorConfig`. Use it only for entities that need this audit model. Be careful with generated `toString`, equality, and hash code methods on entities: they must not traverse lazy associations or expose credentials.

## 6. Mapping and pagination

Follow the explicit builder-based mapping style already used by `UserMapper` and `PaginationMapper`. Mappers are hand-written `@Component` classes; do not introduce MapStruct.

- Map only fields intended for the contract.
- Keep password hashes out of all DTOs.
- Encode passwords through the configured `PasswordEncoder`, not a new hashing implementation.
- Decide and document null behavior rather than returning `null` from a mapper without a caller contract.
- For partial updates, guard each patchable field with `if (request.getX() != null)` so absent values do not overwrite entity state.
- Distinguish "field absent" from "clear this nullable field" when both operations must be supported.
- Reuse `PaginationMapper` for every paged endpoint.
- Do not inject mappers into controllers when the common service already returns response DTOs.

Example:

```java
public PaginationBaseResponseDTO<UserResponseDTO> findByNameContaining(
        String partialName,
        Pageable pageable) {
    Page<User> entities = userManagerService
            .findByNameContaining(partialName, pageable);
    return paginationMapper.toDTO(entities, userMapper::toUserResponseDTO);
}
```

## 7. Security conventions

Follow [Backend Security Guidelines](backend-security-guidelines.md) for authentication services, browser/Bearer contracts, cookies, persisted sessions, action tokens, passwords, account workflows, `@Secured`, ownership checks, CORS, and CSRF. Keep those rules in that guide rather than maintaining a second security contract here.

Security-sensitive persistence uses the managed-entity and cache-freshness rules in [Backend Caching Guidelines](backend-caching-guidelines.md). Security and infrastructure errors use the response mappings in this guide.

## 8. Configuration and environment

`application.yaml` externalizes service, database, cache, pagination, CORS, JWT, file-storage, bootstrap, AOP, and Feign settings through `DOMAIN_SERVICE_*` environment variables. The file is `.yaml`, not `.yml`, and currently uses two-space YAML indentation; preserve that local formatting.

- Externalize every environment-specific value; only safe structural defaults belong directly in YAML.
- Add environment-specific settings through configuration properties, not hard-coded environment checks in business code.
- Use the existing `DOMAIN_SERVICE_` prefix for service-level settings.
- Use `@ConfigurationProperties` for grouped settings, following `CorsProperties` and `AuthProperties`.
- Prefer constructor binding or an explicit `@Autowired` constructor in new properties/configuration code.
- Keep `spring.jpa.hibernate.ddl-auto: none`; Liquibase owns the schema.
- Provide safe local examples without committing real credentials or production secrets.
- Never print configuration secrets in logs or documentation.
- Do not add Eureka `defaultZone`, gRPC server ports, or other microservice-only settings to this monolith template.

`JacksonConfig` establishes the API date formats:

- `LocalDate`: `yyyy-MM-dd`
- `LocalDateTime`: `yyyy-MM-dd HH:mm:ss`

Use these globally configured serializers for ordinary endpoint DTOs. Do not create ad hoc formatters in controllers. `FormatUtil` is available for specialized parsing, but its multi-format behavior should not replace the standard API format without a specific requirement.

CORS is configured through `cors.allowed-origins`. Keep allowed origins explicit and environment-specific; do not broaden origins or credentials merely to bypass a local development error.

`AsyncConfig` defines the shared executor. Use asynchronous execution only when the use case requires it, and remember that transaction and security context do not automatically behave like the calling request thread.

## 9. Database and Liquibase

Follow [Backend Database Guidelines](backend-database-guidelines.md) for the baseline tables, identity/timestamp conventions, native PostgreSQL enums, indexes, deletion semantics, migrations, seed data, and PostgreSQL verification. That guide is the schema authority; this guide retains only the Java persistence practices above.

## 10. Utilities, dates, and enums

- Use `EnumUtil.parseEnum` for normalized, uppercase enum parsing and `parseEnumIgnoreCase` when case-insensitive input is part of the contract.
- Include the field name in enum parsing errors so clients receive a useful message.
- Use `OptionalUtil.getNullIfBlank` only where blank-to-null normalization is intended; do not silently discard required blank input.
- Avoid defaults such as `LocalDate.now()` unless the use case explicitly requires the current date.
- Centralize reusable formatting/parsing behavior rather than duplicating it across services.

Utilities should not become a location for unrelated business logic. If a function is specific to one aggregate and its state, keep it near that aggregate's service, checker, entity, or mapper.

## 11. Testing and verification

The project uses JUnit, AssertJ, Mockito, Spring Boot/Security test support, and Zonky Embedded Postgres. Unit tests run without external infrastructure. `AuthFlowIntegrationTest` and `FileStorageIntegrationTest` each start a real isolated PostgreSQL process, run Liquibase, and exercise MockMvc authentication, authorization, cached role updates, revocation, refresh rotation, registration, pagination, action tokens, native enum mappings, root bootstrap, and file upload/download/delete behavior without requiring Docker. Focused unit tests also cover cache-hit repository avoidance, password exclusion from cached snapshots, local object storage, and Feign header propagation.

For endpoint work, cover the behavior relevant to the change:

- Controller validation and response-envelope shape.
- Authorization for permitted and denied roles.
- Common-service orchestration and transaction boundaries.
- Checker failure cases and exception types.
- Manager/repository queries against realistic entity mappings.
- Password encoding and protection of sensitive response fields.
- Liquibase migration and PostgreSQL integration where schema behavior changes.

From `backend/domain-service`, use the Maven Wrapper:

```bash
./mvnw test
```

On Windows without a Unix-compatible shell:

```text
mvnw.cmd test
```

The integration suite starts and stops its own PostgreSQL process. Compilation alone does not validate JWT login, security filters, repository mappings, or database migrations; run the full wrapper test command before claiming end-to-end success.

## 12. Pre-submit checklist

### Style and structure

- [ ] Names match the existing layer and DTO suffix conventions.
- [ ] Required dependencies use explicit `@Autowired` constructors and `private final` fields; unused imports/fields are removed.
- [ ] New code contains no commented-out implementations or placeholder endpoint responses.
- [ ] Utilities are stateless and business rules remain in their domain layer.

### API and errors

- [ ] Request DTOs use appropriate Jakarta Validation constraints and `@Valid` is present.
- [ ] Success responses use `APIBaseResponseDTO`; pages use `PaginationBaseResponseDTO` and `PaginationMapper`.
- [ ] Any collection whose size is uncertain or may grow uses repository-backed `Pageable` pagination rather than an unbounded list.
- [ ] HTTP status behavior is intentional and compatible with the existing API.
- [ ] Failures use the established exception/advice path without controller-level error formatting.

### Domain and persistence

- [ ] Transactions cover complete write use cases.
- [ ] Controllers do not call repositories, managers, or mappers directly.
- [ ] Repositories query actual Java entity properties.
- [ ] Entity inheritance does not duplicate `id` or `version`.
- [ ] Liquibase changes are additive, non-destructive by default, and aligned with the entity model, including native enum mappings.

### Security and verification

- [ ] Passwords, tokens, secrets, and hashes are not logged or returned.
- [ ] Roles and token claims come from the authenticated user.
- [ ] Route and method authorization follow `SecurityConfig` conventions; controller classes/methods may use `@Secured` with the correct authority names.
- [ ] Relevant Maven tests and end-to-end scenarios have been run, or any unverified behavior is reported explicitly.
