# Backend Security Guidelines

This guide owns authentication, cookie, session, account-security, and authorization conventions for `backend/domain-service`. General error mappings are in [Backend Coding Guidelines](backend-coding-guidelines.md); user-cache freshness and managed-entity rules are in [Backend Caching Guidelines](backend-caching-guidelines.md).

## 1. Component boundaries

Authentication-specific services live in `project.domain.service.auth` and use the `<Purpose>AuthService` name:

| Component | Responsibility |
|---|---|
| `LoginAuthService` | Browser and API login workflows |
| `CookieAuthService` | Create, clear, and read configured HttpOnly cookies |
| `SessionAuthService` | Create, authenticate, refresh, and revoke persisted sessions |
| `JwtAuthService` | Sign/parse JWTs and own issuer, audience, expiry, and claims |
| `TokenGeneratorAuthService` | Generate opaque random credentials and hash them for storage |
| `ActionTokenAuthService` | Issue, validate, consume, and revoke purpose-bound action tokens |
| `PasswordAuthService` | Password change/reset and associated security revocation |
| `AccountAuthService` | Account closure and associated security revocation |
| `UserDetailsAuthService` | Adapt persisted user lookup to Spring Security only |

Other security locations:

- `filter.JwtAuthenticationFilter`: Bearer/cookie extraction and authentication construction;
- `handler.JsonSecurityErrorHandler`: standard JSON `401`/`403` responses;
- `config.SecurityConfig`: filter chain, public routes, broad route policy, and CORS;
- `properties.AuthProperties`: token lifetimes and cookie policy;
- `service.checker.AccountCheckerService`: account-usability and password assertions.

Administrative user CRUD remains in `UserService` and `UserManagerService`. Controllers may handle HTTP cookies and response envelopes, but credential verification, token creation, session state, and password/account workflows belong in `service.auth`.

## 2. Authentication flows

### Browser login

```text
POST /auth/login
    -> verify account state and password
    -> create an auth_sessions row
    -> issue a short-lived access JWT and an opaque refresh credential
    -> set HttpOnly access and refresh cookies
    -> return user and access-expiry metadata, never raw tokens
```

The browser response must not expose an access or refresh token in JSON. HttpOnly cookies lose much of their protection if the same credential is also returned to JavaScript.

### API-client login

`POST /auth/token` is the explicit non-browser Bearer-client contract. It returns an access token with `tokenType: Bearer` and its expiry; it does not set browser cookies or return a browser refresh credential. Clients send it as `Authorization: Bearer <token>`.

### Authenticated request

The filter gives a supplied Bearer credential precedence over the access cookie. It validates the JWT signature, expiry, issuer, and audience, then `SessionAuthService` verifies the persisted session, current account state, password-change cutoff, and current persisted roles.

Malformed or invalid explicit Bearer credentials produce `401`. Invalid cookie credentials are cleared before anonymous public-route handling; protected routes still reject the request. An authenticated user without permission receives `403`.

The JWT subject is the local user ID and its JWT ID (`jti`) is the `auth_sessions.session_uid`. `UserDetailsAuthService.loadUserByUsername` therefore interprets its argument as a user ID, not a display name. JWT authority claims come from actual user roles, but request authentication still loads current authorities from the persisted user.

## 3. HTTP contract

All paths are relative to the configured context path, default `/api/v1`. Success responses use `APIBaseResponseDTO`.

| Endpoint | Access | Behavior |
|---|---|---|
| `POST /auth/login` | Public | Browser login; sets access/refresh cookies; returns user and expiry metadata |
| `POST /auth/register` | Public | Creates an ordinary `USER` account |
| `POST /auth/token` | Public | API-client login; returns a Bearer access token and no cookies |
| `POST /auth/refresh` | Public with refresh cookie | Rotates access/refresh credentials and returns user/expiry metadata |
| `GET /auth/session`, `GET /auth/verify` | Authenticated | Returns the current user and persisted roles |
| `POST /auth/logout` | Authenticated | Revokes the current persisted session and clears both cookies |
| `POST /auth/password/change` | Authenticated | Verifies current password, updates password/security state, revokes sessions/tokens, clears cookies |
| `POST /auth/password/reset` | Public with valid action token | Consumes the reset token, updates password/security state, revokes sessions/tokens |
| `POST /auth/close` | Authenticated | Verifies password, closes/deactivates the account, revokes sessions/tokens, clears cookies |

Do not add an anonymous endpoint that returns a newly issued reset or verification token. `ActionTokenAuthService.issue` is the integration boundary for a trusted delivery adapter such as email.

## 4. Cookie policy

`CookieAuthService` builds both credential cookies from `AuthProperties`; clearing uses the same configured name, path, and security attributes.

| Attribute | Required policy |
|---|---|
| `HttpOnly` | Always enabled for access and refresh credentials |
| `Secure` | Enabled outside local HTTP development |
| `Domain` | Omit so cookies remain host-only |
| `Path` | `/` for access; only the refresh endpoint path for refresh credentials |
| `SameSite` | `Strict` by default where the product flow permits it |
| `Max-Age` | Remaining server-side credential lifetime, never a longer invented lifetime |
| Name | Configurable; a `__Host-` name requires `Secure`, `Path=/`, and no `Domain`, so it does not fit a path-restricted refresh cookie |

The default refresh path is `/api/v1/auth/refresh` and follows the configured servlet context path. Keep access and refresh lifetimes short and externally configurable. Never log cookie values or `Set-Cookie` headers.

CSRF is disabled only with the default host-only `SameSite=Strict` design. A cross-site integration or `SameSite=None` deployment must add explicit CSRF protection and request-origin validation before enablement. CORS allowed origins must remain explicit; credentialed CORS is not a substitute for CSRF design.

## 5. Session and refresh-token rules

- Every authenticated request must have a live `auth_sessions` record. A valid JWT signature alone is insufficient.
- Logout revokes the server-side session as well as clearing browser cookies, so a copied token stops working.
- Browser refresh credentials are opaque random values; only their SHA-256 hashes are persisted.
- Every refresh rotates the refresh credential and its stored hash. Reuse of a previously rotated credential revokes the session.
- Refresh verifies session expiry, refresh expiry, revocation, and current account usability.
- Password changes, password resets, account closure, and other relevant security events revoke all existing sessions and outstanding action tokens.
- Access-token issuance is bounded by both the access-token TTL and the session expiry.
- Keep token signing and claims in `JwtAuthService`; do not rebuild JWT behavior in controllers or domain services.
- Use strong externally supplied signing secrets and inject the UTC `Clock` for deterministic expiry tests.

Persisted session state is authoritative. User role/account snapshots must follow the invalidation rules in the caching guide, and credential verification or account mutations must use managed database entities rather than reconstructed cache principals.

## 6. Passwords and action tokens

Use the singleton `PasswordEncoder` backed by `BCryptPasswordEncoder`. Validate before encoding or saving. The current password policy is 9–128 characters, requires uppercase and lowercase letters, and limits input to 72 UTF-8 bytes because of BCrypt's input limit. That byte limit is encoder-specific, not a universal password rule.

Action tokens must follow this lifecycle:

1. Generate cryptographically secure random material and expose the raw token only to the intended caller/delivery channel.
2. Persist only its hash, with user, purpose, optional target, creation, and expiry.
3. Supersede/revoke active tokens for the same user and purpose when issuing a replacement.
4. Lock the token row for sensitive use and check purpose, expiry, consumption, and revocation.
5. Consume atomically so concurrent requests cannot use the token twice.
6. Return a generic invalid/expired-token failure rather than revealing account existence.
7. Revoke outstanding tokens after relevant password/account security events.

`auth_action_tokens.attempts` is available for attempt tracking; any delivery or verification integration must define and test its retry/rate-limit policy. Never log raw action tokens, passwords, password hashes, bearer tokens, or JWT secrets.

## 7. Authorization conventions

`SecurityConfig` permits only the explicit public authentication routes, restricts `/admin/users/**` to `ADMIN`, and requires authentication elsewhere. Method security enables both `@Secured` and Jakarta annotations.

- **`@Secured` is allowed on controller classes and methods.** Use `@Secured("ADMIN")` or `@Secured({"ADMIN", "USER"})`; shared role constants may be used when a module defines them.
- Use `@PermitAll` only for deliberately public endpoints and keep the route aligned with `SecurityConfig`.
- Broad/public route policy belongs in `SecurityConfig`. A controller protected by `@Secured` is already authenticated by `anyRequest().authenticated()` and does not need a duplicate route-specific role rule.
- Authorities are the enum names `ADMIN` and `USER`, without an implicit `ROLE_` prefix, because configuration uses `hasAuthority`.
- `@Secured` handles roles, not object ownership. Ownership and state-dependent permission checks belong in the relevant common/checker service.
- Keep authorization decisions out of mappers, repositories, and aspects.
- Never rely on stale role claims alone after role/account mutations; preserve current-user loading and cache invalidation.

## 8. Security logging and audit

Use `audit_events` for security/administrative events with actor, action, target, request/correlation ID, timestamp, and bounded redacted details. Define retention for audit data; encryption does not make sensitive payloads suitable for unrestricted logging or indefinite retention.

Request and service logs may include correlation IDs, route/method, outcome, and duration. They must not include request bodies, raw query strings containing credentials, cookies, `Authorization` headers, action tokens, passwords, or decrypted sensitive payloads.

## 9. Configuration

Use `DOMAIN_SERVICE_*` environment variables and `AuthProperties` rather than hard-coded environment branches. Important settings include:

| Variable | Purpose |
|---|---|
| `DOMAIN_SERVICE_JWT_SECRET` | Required externally supplied signing secret |
| `DOMAIN_SERVICE_JWT_ISSUER`, `DOMAIN_SERVICE_JWT_AUDIENCE` | JWT validation contract |
| `DOMAIN_SERVICE_JWT_EXPIRATION_MILLIS` | Access-token TTL, default 15 minutes |
| `DOMAIN_SERVICE_REFRESH_EXPIRATION_MILLIS` | Browser refresh/session TTL, default 7 days |
| `DOMAIN_SERVICE_ACCESS_COOKIE_NAME`, `DOMAIN_SERVICE_REFRESH_COOKIE_NAME` | Cookie names |
| `DOMAIN_SERVICE_REFRESH_COOKIE_PATH` | Restricted refresh path |
| `DOMAIN_SERVICE_COOKIE_SAME_SITE` | SameSite policy, default `Strict` |
| `DOMAIN_SERVICE_COOKIE_SECURE` | Secure flag; enable outside local HTTP development |
| `DOMAIN_SERVICE_ALLOWED_ORIGINS` | Explicit credentialed CORS origins |

Never commit real secrets or print them in logs/documentation.

## 10. Verification checklist

- [ ] Browser login/refresh responses contain no raw access or refresh token.
- [ ] Cookie attributes, refresh path, expiry, and clearing behavior match configuration.
- [ ] Bearer credentials take precedence; invalid explicit credentials return `401` and insufficient permission returns `403`.
- [ ] Logout, password change/reset, account closure, and refresh reuse revoke the appropriate persisted sessions.
- [ ] Expired, revoked, wrong-session, password-invalidated, inactive, and closed-account credentials are rejected.
- [ ] Refresh tokens rotate and only hashes are stored.
- [ ] Action tokens enforce purpose, expiry, revocation, and atomic single use without account-enumeration feedback.
- [ ] `@Secured` role tests cover allowed and denied users; resource tests separately cover ownership.
- [ ] Role/account changes remain coherent under the configured cache provider.
- [ ] Cross-site deployments have explicit CSRF/origin tests before weakening SameSite policy.
- [ ] Logs and audit details contain correlation context but no credentials or sensitive payloads.
