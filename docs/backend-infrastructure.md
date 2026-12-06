# Backend Infrastructure Guidelines

This guide covers file storage, root bootstrap, request/AOP logging, and Feign infrastructure in `backend/domain-service`. See the dedicated guides for [architecture](backend-architecture.md), [coding and errors](backend-coding-guidelines.md), [database/enums](backend-database-guidelines.md), [security](backend-security-guidelines.md), and [caching](backend-caching-guidelines.md).

## 1. File asset storage

The generic file module is enabled by default with local disk storage. Set `DOMAIN_SERVICE_FILE_STORAGE_ENABLED=false` to remove its controller, workflow, and local storage adapter. The metadata schema remains available for later enablement.

### HTTP contract

| Endpoint | Access | Behavior |
|---|---|---|
| `POST /files` multipart | Authenticated `ADMIN` or `USER` | Upload `file` and `purpose`; returns `201` and metadata |
| `GET /files/{id}/content` | Owner or administrator | Download a `READY` asset privately |
| `DELETE /files/{id}?expectedVersion=n` | Owner or administrator | Soft-delete metadata, then remove bytes after commit |

`purpose` is `GENERAL`, `PROFILE`, or `DOCUMENT`. Profile files must be images; document files must be PDFs. PNG/JPEG/PDF detection examines actual bytes rather than trusting the supplied filename or MIME type. Images also have a decoded dimension limit.

### Configuration

| Environment variable | Default | Purpose |
|---|---|---|
| `DOMAIN_SERVICE_FILE_STORAGE_ENABLED` | `true` | Enable the file HTTP/workflow module |
| `DOMAIN_SERVICE_FILE_STORAGE_PROVIDER` | `local` | Select the storage adapter |
| `DOMAIN_SERVICE_FILE_STORAGE_ROOT` | `./data/files` | Local object directory |
| `DOMAIN_SERVICE_FILE_MAX_SIZE` | `10MB` | Multipart and business upload limit |
| `DOMAIN_SERVICE_IMAGE_MAX_SIZE` | `2MB` | Image upload limit |
| `DOMAIN_SERVICE_IMAGE_MAX_DIMENSION` | `8000` | Maximum decoded width or height |

Keep metadata in `file_assets` and bytes behind `service.storage.FileStorageService`. `LocalFileStorageService` accepts only UUID keys, creates objects with `CREATE_NEW`, rejects symlinks for object operations, and resolves keys below the configured root. The database stores no absolute path.

Uploads remove newly written bytes if the metadata transaction rolls back. Deletes save `DELETED` metadata and remove bytes only after commit. Failed physical cleanup is logged for reconciliation rather than reversing an already committed database outcome. Downloads use a filesystem resource; uploads are bounded by the configured small-file limit before in-memory inspection.

The local adapter suits one monolith with a durable volume. For multiple instances, implement a shared object-storage adapter behind `FileStorageService`, select it through configuration, and preserve the same authorization and transaction rules. Never expose a bucket publicly to bypass file permissions.

## 2. Root administrator bootstrap

`runner.RootUserRunner` runs after application initialization and delegates to `RootUserService`. By default, every startup ensures:

- user ID `0` exists;
- its username is `root`;
- it is active;
- it has the `ADMIN` role.

The reserved insert is explicit in `UserRepository` because the normal identity-generated `save()` path must not force an ID. Normal users continue to receive identity-generated IDs.

Set `DOMAIN_SERVICE_ROOT_PASSWORD` to a strong secret before first startup. If it is blank during creation, root receives a random password that is not logged. When a configured password differs from the stored password, startup rotates the hash and revokes existing root sessions. Without a configured password, an existing root password is preserved.

Startup fails rather than allowing ID `0` to belong to another username or allowing `root` to belong to a nonzero ID. Set `DOMAIN_SERVICE_ROOT_BOOTSTRAP_ENABLED=false` only when an external bootstrap process deliberately owns these invariants. Never log the configured or generated password.

## 3. Request tracing and HTTP logging

`RequestLoggingFilter` generates or accepts a bounded request ID, stores it in MDC, returns `X-Request-ID`, and records HTTP method, path, status, and duration. Reuse this correlation ID in application/audit logs.

Request logs must not include cookies, `Authorization` headers, request bodies, raw query strings containing sensitive values, action tokens, or decrypted sensitive payloads. Keep log output and retention deployment-specific; rolling Logback files, log locations, and retention belong in environment configuration rather than source-tree assumptions.

## 4. AOP service logging

`aspect.ServiceLoggingAspect` wraps public methods in `service.common` and `service.auth`. It records:

- request ID from MDC;
- concise class/method signature;
- success or failure outcome;
- duration;
- exception class name on failure.

It does not record arguments, return values, request bodies, passwords, tokens, cookies, or file contents. Successful calls log at `DEBUG`; failures log at `WARN`. Set `DOMAIN_SERVICE_AOP_LOGGING_ENABLED=false` to disable the service aspect.

Keep aspects focused on cross-cutting behavior. Business rules, authorization decisions, and transaction workflows remain explicit in their service layers.

## 5. Shared error handling

`GlobalExceptionAdvice` owns controller/application exception translation, while `handler.JsonSecurityErrorHandler` provides the same response envelope for Spring Security authentication entry points and access-denied handling. Use the mappings and safe-message rules in [Backend Coding Guidelines](backend-coding-guidelines.md) and the security placement rules in [Backend Security Guidelines](backend-security-guidelines.md).

Add focused handlers for expected client or integration failures. Do not expose SQL, downstream response bodies, stack traces, credentials, or internal exception details to clients.

## 6. Feign clients

Put every Feign interface in **`project.domain.client`**. `FeignClientConfig` enables scanning only for that package. Do not place Feign interfaces in `service.client`, `controller`, or `config`.

```java
package project.domain.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "billing", url = "${clients.billing.url}")
public interface BillingClient {

    @GetMapping("/accounts/{id}")
    BillingAccountDTO findAccount(@PathVariable Long id);
}
```

Keep request/response contracts in `model.dto` or a dedicated integration model package. Inject the client into a common service and translate downstream failures at the service/advice boundary; do not call it directly from a controller.

Defaults:

- connect timeout: `DOMAIN_SERVICE_FEIGN_CONNECT_TIMEOUT_MILLIS=5000`;
- read timeout: `DOMAIN_SERVICE_FEIGN_READ_TIMEOUT_MILLIS=10000`;
- log level: `DOMAIN_SERVICE_FEIGN_LOG_LEVEL=BASIC`.

The request interceptor forwards only `Authorization` and `X-Request-ID` from the current request. It does **not** forward cookies, because forwarding browser refresh credentials to another origin would leak them. Avoid `FULL` Feign logging for authenticated clients; headers and bodies can contain secrets.

Each client must have an explicit URL and appropriate timeout/log-level overrides where necessary. Service discovery is not part of this monolith template.

## 7. Verification

Run from `backend/domain-service`:

```bash
./mvnw test
```

`FileStorageIntegrationTest` covers Liquibase/PostgreSQL enum mappings, root ID `0`, idempotent bootstrap, upload inspection, owner authorization, download bytes, soft deletion, and physical cleanup. `LocalFileStorageServiceTest` covers opaque-key persistence and duplicate-key behavior. `FeignClientConfigTest` verifies safe request-header propagation.

For deployment, also verify that the storage volume survives restart, the root secret comes from the deployment secret store, disabled file storage exposes no `/files` routes, request logs exclude credentials, and downstream Feign URLs cannot receive browser cookies.
