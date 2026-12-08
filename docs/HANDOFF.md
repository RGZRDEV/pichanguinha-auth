# Session Handoff — `pichanguinha-auth`

> Documento vivo de continuidad entre **MacBook (macOS)** y **PC de escritorio (Windows)**. Mantener siempre rutas relativas y sin credenciales.

## Estado Actual

- **Última actualización:** 2026-12-08 (desde macOS)
- **Estado de Git:**
  - Rama activa: `develop` (sincronizada con `origin/develop` y `main`)
  - Última release estable en `main`: **`v0.2.1`**
  - Ramas publicadas en GitHub: `feat/auth-service-core`, `feat/recovery-and-2fa`, `docs/swagger-and-environments`
- **Entornos en vivo:**
  - Producción (`main`): `https://auth.pichanguinha.dev` (Railway + `PostgresAuth` + Resend `mail.pichanguinha.dev`, `RS256` `kid=pichanguinha-auth-prod-1`)
  - Swagger UI producción: `https://auth.pichanguinha.dev/swagger-ui.html`
- **Último hito:** Release **`v0.2.1`** completando documentación integral (`README.md`, `DEPLOY.md`, `docs/ENVIRONMENTS.md`) y anotaciones OpenAPI/Swagger en los 6 controladores y 11 DTOs (`9/9` tests en verde).

## Decisiones Técnicas Vigentes

- **Estrategia de entornos:** aislamiento estricto entre Local, Staging (`develop`) y Producción (`main`) documentado en [`docs/ENVIRONMENTS.md`](./ENVIRONMENTS.md).
- **Flujo Git obligatorio:** `feat/*` / `fix/*` / `docs/*` desde `develop` → pruebas → `--no-ff` a `develop` (Staging) → `--no-ff` a `main` + tag SemVer anotado (Producción).
