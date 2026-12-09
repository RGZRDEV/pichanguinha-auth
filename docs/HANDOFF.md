# Session Handoff — `pichanguinha-auth`

> Documento vivo de continuidad entre **MacBook (macOS)** y **PC de escritorio (Windows)**. Mantener siempre rutas relativas y sin credenciales.

## Estado Actual

- **Última actualización:** 2026-12-08 (desde macOS)
- **Estado de Git:**
  - Rama activa: `develop` (sincronizada con `origin/develop` y `main`)
  - Última release estable en `main`: **`v0.2.2`**
  - Ramas publicadas en GitHub: `feat/auth-service-core`, `feat/recovery-and-2fa`, `docs/swagger-and-environments`, `docs/didactic-onboarding-swagger`
- **Entornos en vivo:**
  - Producción (`main`): `https://auth.pichanguinha.dev` (Railway + `PostgresAuth` + Resend `mail.pichanguinha.dev`, `RS256` `kid=pichanguinha-auth-prod-1`)
  - Swagger UI: en Local/Staging activo en `/swagger-ui.html`; en Producción deshabilitado por defecto salvo `APP_SWAGGER_ENABLED=true`.
- **Último hito:** Release **`v0.2.2`** con documentación didáctica multi-dispositivo (`README.md`, `.env.example` alineado, `docs/ENVIRONMENTS.md`) y anotación OpenAPI/Swagger completa de los 11 DTOs de respuesta y 6 controladores.

## Decisiones Técnicas Vigentes

- **Estrategia de entornos:** aislamiento estricto entre Local, Staging (`develop`) y Producción (`main`) documentado en [`docs/ENVIRONMENTS.md`](./ENVIRONMENTS.md).
- **Flujo Git obligatorio:** `feat/*` / `fix/*` / `docs/*` desde `develop` → pruebas → `--no-ff` a `develop` (Staging) → `--no-ff` a `main` + tag SemVer anotado (Producción).
