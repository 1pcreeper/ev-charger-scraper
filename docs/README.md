# Project Documentation

These documents define the conventions for this repository. They describe the current template and the rules for extending it; they are not a history of earlier implementations.

## Scope

- **Backend:** `backend/domain-service` is a Java 23, Spring Boot 3.5.7, Maven, PostgreSQL monolith. The backend guides apply to this module.
- **Frontend:** `frontend` is currently empty. Do not infer a framework or establish frontend conventions until an implementation exists.

## Reading order

1. Start with [Backend Layered Architecture](backend-architecture.md) to understand package boundaries and request flow.
2. Follow [Backend Coding Guidelines](backend-coding-guidelines.md) for everyday Java, API, validation, error, transaction, and testing decisions.
3. Consult the topic guide for the area being changed:
   - [Backend Database Guidelines](backend-database-guidelines.md)
   - [Backend Security Guidelines](backend-security-guidelines.md)
   - [Backend Caching Guidelines](backend-caching-guidelines.md)
   - [Backend Infrastructure Guidelines](backend-infrastructure.md)

## Document index

| Document | Owns |
|---|---|
| [Backend Layered Architecture](backend-architecture.md) | Request flow, dependency rules, package responsibilities, domain-creation workflow, and optional module boundaries |
| [Backend Coding Guidelines](backend-coding-guidelines.md) | Java style, naming, DTOs, validation, API envelopes, pagination, errors, transactions, configuration, testing, and review checks |
| [Backend Database Guidelines](backend-database-guidelines.md) | Baseline tables, schema conventions, native PostgreSQL enums, Liquibase migrations, indexes, and data lifecycle |
| [Backend Security Guidelines](backend-security-guidelines.md) | Browser and Bearer authentication, cookies, session revocation, action tokens, account workflows, and authorization |
| [Backend Caching Guidelines](backend-caching-guidelines.md) | Caffeine defaults, cache-aside services, safe user snapshots, invalidation, failure handling, and optional Redis migration |
| [Backend Infrastructure Guidelines](backend-infrastructure.md) | File storage, root bootstrap, request/AOP logging, Feign clients, and infrastructure verification |

Each topic has one primary home. Follow links for details rather than copying a second version of the same rule into another guide.

## Rule strength

- **Must:** an architectural, security, or correctness requirement.
- **Should:** the default convention; a deviation needs a clear reason.
- **May:** an optional pattern to use only when it adds value.

Existing code is not automatically the preferred example merely because it compiles. Apply these conventions to new work and relevant refactoring while preserving public API compatibility unless a contract change is explicitly requested.
