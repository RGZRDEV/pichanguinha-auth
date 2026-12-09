# Estrategia de Entornos — Local, Pruebas (Staging) y Producción

Para seguir desarrollando nuevas características sin poner en riesgo los usuarios, sesiones ni datos reales de **`www.pichanguinha.dev`**, el ecosistema **Pichanguinha FC** trabaja con **3 entornos completamente aislados**.

---

## 1. Mapa de Entornos

| Dimensión | **1. Local (Desarrollo)** | **2. Pruebas / Staging (Pre-producción)** | **3. Producción (Público)** |
| :--- | :--- | :--- | :--- |
| **Rama Git fuente** | `feat/*` / `fix/*` | **`develop`** | **`main`** (con tags SemVer `vX.Y.Z`) |
| **Web (`pichanguinha-fc-web`)** | `http://localhost:5173` (Vite) | Vercel **Preview** (`develop`) | `https://www.pichanguinha.dev` |
| **Core API (`pichanguinha-fc`)** | `http://localhost:8080` | Railway Env `staging` (`api-staging.pichanguinha.dev`) | `https://api.pichanguinha.dev` |
| **Auth API (`pichanguinha-auth`)** | `http://localhost:8082` | Railway Env `staging` (`auth-staging.pichanguinha.dev`) | `https://auth.pichanguinha.dev` |
| **Bases de datos PostgreSQL** | Docker local (`pichanguinha_fc` + `pichanguinha_auth`) | `PostgresStaging` + `PostgresAuthStaging` aislados | `Postgres` + `PostgresAuth` en Railway |
| **Proveedor de fútbol** | `espn` o `simulated` *(0 gasto de cuota)* | `espn` o `simulated` *(ideal para probar goles SSE)* | **`api-football`** (Plan Pro, 9 ligas) |
| **Proveedor de correo** | `LoggingEmailSender` (`[LOCAL EMAIL]` en consola) | `log` *(o Resend en correo de pruebas)* | **`resend`** (`no-reply@mail.pichanguinha.dev`) |
| **Claves JWT / AES** | Efímeras o locales en `.env` | Claves dedicadas de Staging *(distintas de Prod)* | Claves estáticas propias en Railway Prod |
| **Swagger UI** | `/swagger-ui.html` en `:8080` y `:8082` | Habilitado (`APP_SWAGGER_ENABLED=true`) | Core: habilitado (`api.pichanguinha.dev/swagger-ui.html`)<br/>Auth: deshabilitado por defecto salvo `APP_SWAGGER_ENABLED=true` |

> **Regla de oro:** Staging y Local **nunca** deben compartir base de datos, API keys de pago ni claves RSA/AES con Producción. Así, incluso una prueba destructiva en Staging jamás podrá validar un token ni tocar una tabla de Producción.

---

## 2. Flujo Git Obligatorio de Promoción

```text
  feat/* o fix/*  ──▶  Tests locales ✅  ──▶  develop (Staging)  ──▶  Pruebas E2E ✅  ──▶  main + Tag (Prod)
```

1. **Desarrollo (`feat/*` o `fix/*` desde `develop`):**
   - Implementas cambios en local contra Docker PostgreSQL (`:8080`, `:8082`, `:5173`).
   - Ejecutas tests automatizados (`./gradlew test`, `npm run lint && npm run test && npm run build`).
2. **Integración en `develop` (Entorno de Pruebas / Staging):**
   - Merge `--no-ff` de la rama a `develop` y `git push origin develop`.
   - Vercel despliega automáticamente un Preview de `develop` y Railway `staging` despliega el código nuevo conectado a `PostgresStaging` / `PostgresAuthStaging`.
   - Validamos flujo completo en navegador y Swagger UI sin tocar a usuarios reales.
3. **Promoción a `main` (Producción):**
   - Solo cuando Staging pasa sin errores, se hace merge `--no-ff` de `develop` → `main` y se crea un tag SemVer anotado (`vX.Y.Z`).

---

## 3. Cómo Montar el Entorno Staging en 10 Minutos (Opcional en Railway + Vercel)

1. **Railway → Project Settings → Environments → `+ New Environment` (`staging`):**
   - Configura que los servicios en `staging` escuchen la rama **`develop`** (en vez de `main`).
   - En `pichanguinha-fc` (`staging`): usa `APP_PROVIDER_MODE=simulated` (para disparar goles instantáneos con `/api/v1/admin/simulator/tick`) o `espn`, `APP_AUTH_JWKS_URL=https://<auth-staging>.up.railway.app/.well-known/jwks.json`, y `CORS_ALLOWED_ORIGINS` con la URL Preview de Vercel.
   - En `pichanguinha-auth` (`staging`): genera un par RSA/AES distinto con `openssl`, usa `APP_MAIL_PROVIDER=log` y `APP_FRONTEND_BASE_URL` apuntando al Preview de Vercel.
2. **Vercel → `pichanguinha-fc-web` → Settings → Environment Variables:**
   - Para el scope **Production** (`main`): `https://api.pichanguinha.dev/api/v1` y `https://auth.pichanguinha.dev/api`.
   - Para el scope **Preview** (rama **`develop`**): apunta `VITE_API_BASE_URL` y `VITE_AUTH_API_BASE_URL` a tus URLs de Railway `staging`.
   - En tu **Branch Deployment URL** de Vercel (por ejemplo `pichanguinha-fc-web-git-develop-rgzr.vercel.app`) tendrás un ambiente web permanente reflejando `develop`.

---

## 4. Cómo Levantar Todo en Otro Dispositivo (Resumen Rápido)

1. Clona `pichanguinha-fc`, `pichanguinha-auth` y `pichanguinha-fc-web` dentro de una misma carpeta `pichanguinha/`.
2. En `pichanguinha-fc`: copia `.env.example` → `.env`, ejecuta `docker compose up -d` y crea la base aislada:
   `docker exec -it pichanguinha-postgres psql -U pichanguinha -d pichanguinha_fc -c "CREATE DATABASE pichanguinha_auth;"`
3. En `pichanguinha-auth`: copia `.env.example` → `.env` y ejecuta `./gradlew bootRun` (`.\gradlew.bat bootRun` en Windows) → queda arriba en `:8082`.
4. Levanta `pichanguinha-fc` (`:8080`) y `pichanguinha-fc-web` (`:5173`). El detalle completo de variables y solución de problemas está en [`README.md`](../README.md).
