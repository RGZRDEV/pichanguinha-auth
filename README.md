# `pichanguinha-auth`

Microservicio dedicado de **identidad, autenticación, sesiones persistentes, 2FA y gestión de cuentas** para el ecosistema **Pichanguinha FC**.

## Rol en la Arquitectura (3 Repositorios)

1. **`pichanguinha-fc-web`:** SPA en React 19 + React Router v7 + TypeScript (Vercel). Consume este servicio bajo `/auth-api/*` (proxy same-origin para cookies `HttpOnly; SameSite=Lax`) y mantiene el Access JWT solo en memoria.
2. **`pichanguinha-auth` (este repositorio):** Único emisor de identidad y tokens (`Argon2id`, Access JWT `RS256`, Refresh Token opaco rotatorio con `family_id`, `GET /.well-known/jwks.json`, perfil, sesiones activas, 2FA TOTP AES-256-GCM y recuperación de contraseña).
3. **`pichanguinha-fc`:** *Resource Server* stateless de partidos, tablas y favoritos (`user_favorite_teams`), que valida los JWTs consultando la clave pública JWKS de `pichanguinha-auth`.

## Endpoints Planificados (Fase 2 & Fase 5)

- **Descubrimiento JWKS:** `GET /.well-known/jwks.json`
- **Auth & Sesiones (`/api/v1/auth/**`):** `POST /register`, `/login`, `/2fa/verify`, `/refresh`, `/logout`, `/logout-all`, `/forgot-password`, `/reset-password`
- **Cuenta propia (`/api/v1/me/**`):** `GET/PATCH /profile`, `PUT /password`, `GET /sessions`, `DELETE /sessions/{id}`, `POST /2fa/setup`, `POST /2fa/confirm`, `DELETE /2fa`
- **Administración (`/api/v1/admin/users/**`):** listado paginado, cambio de rol (`USER` ↔ `ADMIN`) y activación/desactivación.

## Plan Maestro

Revisa la arquitectura completa, flujos, matriz de riesgos y hoja de ruta en [`docs/plans/auth-accounts-plan.md`](docs/plans/auth-accounts-plan.md).
