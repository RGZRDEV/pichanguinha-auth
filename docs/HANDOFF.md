# Session Handoff — `pichanguinha-auth`

> Documento vivo de continuidad entre **MacBook (macOS)** y **PC de escritorio (Windows)**. Mantener siempre rutas relativas y sin credenciales.

## Estado Actual

- **Última actualización:** 2026-12-06 (desde macOS)
- **Estado de Git:**
  - Rama activa: `develop` (sincronizada con `origin/develop` y `main`)
  - Última release estable en `main`: **`v0.1.0`**
  - Ramas publicadas en GitHub: `feat/auth-service-core`
- **Último hito:** Release **`v0.1.0`** completando la **Fase 2** (`feat/auth-service-core`): microservicio Java 25 + Spring Boot 4.2 con `Argon2id`, Access JWT `RS256` + `/.well-known/jwks.json`, Refresh Cookie `HttpOnly; SameSite=Lax` con rotación y detección de reuso, perfiles, sesiones activas y administración paginada (`4/4` tests en verde).

## Próximo Paso Exacto (Fase 3 en `pichanguinha-fc-web`)

1. Conectar `pichanguinha-fc-web` con `pichanguinha-auth` (configurar `VITE_AUTH_API_BASE_URL` en local + rewrites `/auth-api/:path*` en `vercel.json`) y probar registro, login y persistencia de sesión al recargar (`F5`).
2. Completar las vistas conectadas de `/perfil` (edición, sesiones activas, cambio de contraseña) y `/admin/usuarios`.
3. Continuar luego con **Fase 4 (`pichanguinha-fc`, `feat/jwt-resource-server-favorites`)** y **Fase 5 (Recovery + 2FA TOTP)**.
