# Changelog — `pichanguinha-auth`

Todos los cambios relevantes del servicio de autenticación se documentan en este archivo usando [Semantic Versioning](https://semver.org/) independiente respecto a `pichanguinha-fc` y `pichanguinha-fc-web`.

## [0.1.0] - 2026-12-06

### Added
- **Microservicio de Identidad y Sesiones Persistentes (`feat/auth-service-core`):**
  - Proyecto Java 25 + Spring Boot `4.2.0` + Spring Security + Gradle `9.9.2` + `Dockerfile` + GitHub Actions CI (`.github/workflows/ci.yml`).
  - Migración Flyway `V1__init_auth_schema.sql`: `users` (`UUID`), `refresh_tokens` (con `family_id` y rotación), `password_reset_tokens` y `user_recovery_codes`.
  - Seguridad de alta gama: hashing **`Argon2id`** (`bcprov-jdk18on`), Access JWT **`RS256`** (15 min) verificable vía **`GET /.well-known/jwks.json`**, cookies **`HttpOnly; SameSite=Lax`** para Refresh Tokens opacos rotatorios con detección de robo por `family_id`, rate limiting estricto en `/api/v1/auth/**` y errores RFC 7807 `ProblemDetail`.
  - Endpoints implementados: `/api/v1/health`, `/.well-known/jwks.json`, `/api/v1/auth/{register,login,refresh,logout,logout-all}`, `/api/v1/me/{profile,password,sessions}` y `/api/v1/admin/users/**`.
  - Cobertura de pruebas unitarias y de integración (`RsaJwtServiceTest`, `AuthAndSecurityIntegrationTest`, `4/4` suites en verde).

## [Unreleased]

### Added
- Inicialización del repositorio `pichanguinha-auth` con estructura base, reglas (`AGENTS.md`), plantillas de entorno (`.env.example`, `.env.production.example`), documento de continuidad (`docs/HANDOFF.md`) y plan maestro de 3 repositorios (`docs/plans/auth-accounts-plan.md`).
