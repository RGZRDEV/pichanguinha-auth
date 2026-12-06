# Session Handoff — `pichanguinha-auth`

> Documento vivo de continuidad entre **MacBook (macOS)** y **PC de escritorio (Windows)**. Mantener siempre rutas relativas y sin credenciales.

## Estado Actual

- **Última actualización:** 2026-12-06 (desde macOS)
- **Estado de Git:**
  - Ramas creadas: `main`, `develop`, `feat/auth-service-core`
  - Rama activa: `feat/auth-service-core` (lista para iniciar **Fase 2** tras completar Fase 1 de rutas en `pichanguinha-fc-web`)
- **Último hito:** Repositorio creado y plan maestro de 3 repositorios (`docs/plans/auth-accounts-plan.md`) definido y sincronizado con `pichanguinha-fc` y `pichanguinha-fc-web`.

## Próximo Paso Exacto (Fase 2)

1. Generar el esqueleto Spring Boot `4.2.x` + Java 25 + Gradle (`build.gradle`, `Dockerfile`, `.github/workflows/ci.yml`).
2. Implementar migración Flyway `V1__init_auth_schema.sql` (`users` UUID, `refresh_tokens`, `password_reset_tokens`, `user_recovery_codes`).
3. Implementar `Argon2id`, `RsaJwtService` (`RS256` + `/.well-known/jwks.json`), `AuthController` (register, login, refresh con cookie `HttpOnly; SameSite=Lax`, logout), `UserProfileController`, `AdminUserController` y tests de integración.
