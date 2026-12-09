# Changelog — `pichanguinha-auth`

Todos los cambios relevantes del servicio de autenticación se documentan en este archivo usando [Semantic Versioning](https://semver.org/) independiente respecto a `pichanguinha-fc` y `pichanguinha-fc-web`.

## [0.3.0] - 2026-12-09

### Added
- **Preferencias persistentes por usuario (`feat/user-preferences-persistence`):**
  - Nueva migración Flyway [`V2__add_user_preferences.sql`](./src/main/resources/db/migration/V2__add_user_preferences.sql) añadiendo `time_format` (`24h` por defecto) y `preferred_theme` (`dark` | `light`) en `users`.
  - Nuevo DTO [`UpdatePreferencesRequest.java`](./src/main/java/com/rigozdev/pichanguinha_auth/dto/UpdatePreferencesRequest.java) y endpoint `PATCH /api/v1/me/preferences` en [`UserProfileController.java`](./src/main/java/com/rigozdev/pichanguinha_auth/controller/UserProfileController.java) documentado en Swagger/OpenAPI.
  - Exposición y actualización opcional en [`UserProfileResponse.java`](./src/main/java/com/rigozdev/pichanguinha_auth/dto/UserProfileResponse.java) y [`UpdateProfileRequest.java`](./src/main/java/com/rigozdev/pichanguinha_auth/dto/UpdateProfileRequest.java), con cobertura de integración en [`AuthAndSecurityIntegrationTest.java`](./src/test/java/com/rigozdev/pichanguinha_auth/AuthAndSecurityIntegrationTest.java).

## [0.2.2] - 2026-12-08

### Documentation & OpenAPI
- **Swagger / OpenAPI ultra-descriptivo (`docs/didactic-onboarding-swagger`):**
  - Anotados con `@Schema(description, example)` los **11 DTOs de respuesta** (`AuthTokenResponse`, `UserProfileResponse`, `SessionInfoResponse`, `AdminUserResponse`, `PageResponse`, `HealthResponse`, `TwoFactorStatusResponse`, `TwoFactorSetupResponse`, `TwoFactorEnableResponse`, `RecoveryCodesResponse`, `MessageResponse`).
  - Enriquecido `OpenApiConfig` con el mapa de roles de los 3 repositorios, guía paso a paso **"Cómo probar esta API desde Swagger UI"** y aclaración sobre `APP_SWAGGER_ENABLED` en producción.
  - Ampliadas las descripciones `@Operation` en los 6 controladores explicando finalidad, cuándo se invoca desde el frontend/core y efectos internos.
- **Onboarding didáctico multi-dispositivo:**
  - Reescritura didáctica de [`README.md`](./README.md) con diagrama Mermaid del ecosistema, recorrido de sesión/F5/favoritos, requisitos (Git, JDK 25, Docker), paso a paso completo para macOS/Linux y Windows PowerShell, glosario de variables de entorno y tabla de troubleshooting.
  - Alineado [`.env.example`](./.env.example) (`DB_PASSWORD=pichanguinha_dev_pwd` + `APP_SWAGGER_ENABLED=true`) y actualizado [`docs/ENVIRONMENTS.md`](./docs/ENVIRONMENTS.md).

## [0.2.1] - 2026-12-08

### Documentation & OpenAPI
- **Swagger UI / OpenAPI 3 descriptivo (`docs/swagger-and-environments`):**
  - `OpenApiConfig`: versión dinámica desde `BuildProperties`, descripción arquitectónica completa (Argon2id, RS256/JWKS, cookies `HttpOnly`, 2FA AES-256-GCM, recuperación Resend, RFC 7807), servidores auto-detectados (`/`, `https://auth.pichanguinha.dev`, `http://localhost:8082`) y esquemas `BearerAuth` + `RefreshCookie`.
  - Anotaciones completas `@Tag`, `@Operation`, `@Parameter`, `@ApiResponses` y `@Schema` en los 6 controladores y 11 DTOs de entrada, con test dedicado en `AuthAndSecurityIntegrationTest` (`9/9` suites/tests en verde).
- **Documentación integral del repositorio:** actualizado `README.md` y añadidos [`DEPLOY.md`](./DEPLOY.md) y [`docs/ENVIRONMENTS.md`](./docs/ENVIRONMENTS.md) definiendo aislamiento completo entre Local, Staging (`develop`) y Producción (`main`).

## [0.2.0] - 2026-12-06

### Added
- **Recuperación de Contraseña por Correo y Verificación en Dos Pasos 2FA TOTP (`feat/recovery-and-2fa`):**
  - `EmailSender` (`LoggingEmailSender` en desarrollo local + `ResendEmailSender` por HTTPS en producción) y `PasswordRecoveryService` con tokens opacos de un solo uso (30 min, almacenados como `SHA-256` en `password_reset_tokens`), respuesta genérica anti-enumeración en `POST /api/v1/auth/forgot-password` y revocación automática de todas las sesiones activas al confirmar `POST /api/v1/auth/reset-password`.
  - `TotpService`: algoritmo RFC 6238 (`HMAC-SHA1`, 6 dígitos, paso 30 s, ventana ±1), cifrado **AES-256-GCM** de secretos TOTP en reposo (`v1:...`), generación de URI `otpauth://` y 8 códigos de respaldo legibles (`XXXX-XXXX`) hasheados con **Argon2id** en `user_recovery_codes`.
  - Flujo de desafío 2FA en `RsaJwtService` + `AuthService` (`purpose="2fa_challenge"` de 5 min bloqueado en endpoints normales `/me`) y `POST /api/v1/auth/2fa/verify`.
  - Nuevos endpoints protegidos en `TwoFactorController` (`/api/v1/me/2fa/{status,setup,enable,disable,recovery-codes/regenerate}`).
  - Cobertura unitaria e integración añadida en `TotpServiceTest` y `RecoveryAndTwoFactorIntegrationTest` (`8/8` tests en verde).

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
