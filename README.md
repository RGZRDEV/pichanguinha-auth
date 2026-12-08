# `pichanguinha-auth` — Microservicio de Identidad y Seguridad

Microservicio dedicado de **identidad, autenticación, sesiones persistentes, verificación en dos pasos (2FA TOTP), recuperación de contraseñas y administración de usuarios** para el ecosistema **Pichanguinha FC**.

## Entornos en Vivo

| Recurso | Producción (`main`) | Desarrollo Local |
| :--- | :--- | :--- |
| **Servicio Auth** | https://auth.pichanguinha.dev | http://localhost:8082 |
| **Swagger UI (OpenAPI)** | https://auth.pichanguinha.dev/swagger-ui.html | http://localhost:8082/swagger-ui.html |
| **Health Check** | https://auth.pichanguinha.dev/api/v1/health | http://localhost:8082/api/v1/health |
| **JWKS Público (`RS256`)** | https://auth.pichanguinha.dev/.well-known/jwks.json | http://localhost:8082/.well-known/jwks.json |
| **Aplicación Web** | https://www.pichanguinha.dev | http://localhost:5173 |

- **Core Fútbol (`pichanguinha-fc`):** https://github.com/RGZRDEV/pichanguinha-fc
- **Frontend Web (`pichanguinha-fc-web`):** https://github.com/RGZRDEV/pichanguinha-fc-web
- **Guía de despliegue (Railway + Cloudflare + Resend):** [`DEPLOY.md`](./DEPLOY.md)
- **Estrategia de entornos (Local / Staging / Producción):** [`docs/ENVIRONMENTS.md`](./docs/ENVIRONMENTS.md)

## Arquitectura y Garantías Criptográficas

1. **Hashing irreversible de contraseñas (`Argon2id`):** `Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()` (`bcprov-jdk18on`) con *salt* aleatorio único por usuario. Ni la base de datos ni el panel admin permiten recuperar contraseñas en claro.
2. **Access JWT asimétrico (`RS256`) + JWKS:** tokens cortos (15 min) firmados con clave privada RSA-2048. El microservicio `pichanguinha-fc` valida los tokens de forma stateless leyendo `/.well-known/jwks.json`.
3. **Refresh Token en cookie `HttpOnly; SameSite=Lax`:** token opaco almacenado como hash **SHA-256** en `refresh_tokens`, con rotación por cada `/refresh` y revocación automática de toda la familia (`family_id`) ante reuso fuera de la ventana de gracia.
4. **2FA TOTP (`RFC 6238`) + Códigos de respaldo:** secretos de 160 bits cifrados en reposo con **AES-256-GCM** (`v1:...`), 8 códigos de respaldo `XXXX-XXXX` hasheados con **Argon2id**, y `challengeToken` de 5 min (`purpose="2fa_challenge"`) rechazado explícitamente en endpoints `/api/v1/me/**`.
5. **Recuperación de contraseña:** tokens opacos de 30 min (`SHA-256` en `password_reset_tokens`), respuesta genérica anti-enumeración, envío vía **Resend HTTPS API** (`no-reply@mail.pichanguinha.dev`) en producción o `LoggingEmailSender` en desarrollo, y revocación de todas las sesiones activas al cambiar la clave.
6. **Observabilidad de API:** documentación interactiva completa con OpenAPI 3 / Swagger UI (`/swagger-ui.html`), rate limiting estricto por IP en `/api/v1/auth/**` y errores **RFC 7807 (`application/problem+json`)**.

## Stack Tecnológico

- **Lenguaje / Runtime:** Java 25 (`eclipse-temurin:25-jre-alpine` en contenedor)
- **Framework:** Spring Boot `4.2.0` (`webmvc`, `data-jpa`, `flyway`, `security`, `validation`), Gradle `9.9.2`
- **Criptografía:** `nimbus-jose-jwt:10.0.2`, `bcprov-jdk18on:1.80`, JCA (`AES/GCM/NoPadding`, `HmacSHA1`)
- **Base de datos:** PostgreSQL 16/18 aislado (`pichanguinha_auth` / `PostgresAuth`), Flyway [`V1__init_auth_schema.sql`](src/main/resources/db/migration/V1__init_auth_schema.sql)

## Mapa Completo de Endpoints

| Grupo | Método y Ruta | Seguridad | Descripción |
| :--- | :--- | :--- | :--- |
| **Discovery** | `GET /.well-known/jwks.json` | Público | Clave pública RSA (`kty`, `kid`, `alg=RS256`, `n`, `e`) |
| **Health** | `GET /api/v1/health` | Público | Estado, versión, `keyId` y algoritmo activo |
| **Auth** | `POST /api/v1/auth/register` | Público (RL) | Registro + cookie `HttpOnly` + Access JWT |
| **Auth** | `POST /api/v1/auth/login` | Público (RL) | Login (`Access JWT` o desafío `requiresTwoFactor`) |
| **Auth** | `POST /api/v1/auth/2fa/verify` | Público (RL) | Completa login con código TOTP o respaldo |
| **Auth** | `POST /api/v1/auth/refresh` | Cookie `HttpOnly` | Rotación de sesión y nuevo Access JWT |
| **Auth** | `POST /api/v1/auth/logout` | Cookie `HttpOnly` | Cierra la familia de sesión del dispositivo actual |
| **Auth** | `POST /api/v1/auth/logout-all` | Bearer JWT | Revoca todas las sesiones activas de la cuenta |
| **Recovery** | `POST /api/v1/auth/forgot-password` | Público (RL) | Solicita enlace de restablecimiento (anti-enumeración) |
| **Recovery** | `POST /api/v1/auth/reset-password` | Público (RL) | Cambia clave con token de un solo uso y revoca sesiones |
| **Perfil** | `GET /api/v1/me/profile` | Bearer JWT | Obtiene datos propios |
| **Perfil** | `PATCH /api/v1/me/profile` | Bearer JWT | Actualiza `displayName`, `bio` y liga preferida |
| **Perfil** | `PUT /api/v1/me/password` | Bearer JWT | Cambia contraseña actual y revoca sesiones previas |
| **Sesiones** | `GET /api/v1/me/sessions` | Bearer JWT | Lista sesiones activas marcando la actual |
| **Sesiones** | `DELETE /api/v1/me/sessions/{sessionId}` | Bearer JWT | Revoca una sesión específica |
| **2FA** | `GET /api/v1/me/2fa/status` | Bearer JWT | Estado 2FA y cantidad de códigos de respaldo restantes |
| **2FA** | `POST /api/v1/me/2fa/setup` | Bearer JWT | Genera secreto Base32 cifrado + URI `otpauth://` |
| **2FA** | `POST /api/v1/me/2fa/enable` | Bearer JWT | Confirma TOTP, activa 2FA y devuelve 8 códigos |
| **2FA** | `POST /api/v1/me/2fa/disable` | Bearer JWT | Desactiva 2FA (exige contraseña actual + código) |
| **2FA** | `POST /api/v1/me/2fa/recovery-codes/regenerate` | Bearer JWT | Regenera 8 códigos invalidando los anteriores |
| **Admin** | `GET /api/v1/admin/users` | Bearer (`ADMIN`) | Listado paginado y búsqueda por email/usuario/nombre |
| **Admin** | `PATCH /api/v1/admin/users/{userId}/role` | Bearer (`ADMIN`) | Cambia rol (`USER` ↔ `ADMIN`) |
| **Admin** | `PATCH /api/v1/admin/users/{userId}/status` | Bearer (`ADMIN`) | Habilita o suspende cuenta (con protección auto-suspensión) |

## Puesta en Marcha Local

1. Asegúrate de tener PostgreSQL corriendo (por ejemplo el contenedor de `../pichanguinha-fc/docker-compose.yml`) con una base de datos aislada `pichanguinha_auth`.
2. Copia `.env.example` a `.env` (ignorado por Git) y completa `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`.
3. Ejecuta pruebas y levanta el servicio:
   ```bash
   ./gradlew test
   ./gradlew bootRun
   ```
   - Servicio: `http://localhost:8082`
   - Swagger UI: `http://localhost:8082/swagger-ui.html`
   - En desarrollo local (`APP_MAIL_PROVIDER=log`), los enlaces de `/forgot-password` se imprimen en el log del servidor con prefijo `[LOCAL EMAIL]`.

## Plan Maestro

Revisa el diseño completo de los 3 repositorios en [`docs/plans/auth-accounts-plan.md`](docs/plans/auth-accounts-plan.md).
