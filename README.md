# 🔐 Pichanguinha Auth — Microservicio de Identidad y Seguridad

> **¿Qué es este repositorio en una frase?**
> Es el **"guardia de identidad"** de todo el ecosistema **Pichanguinha FC**: se encarga exclusivamente de crear cuentas, verificar contraseñas (`Argon2id`), recordar sesiones persistentes (cookies `HttpOnly`), proteger cuentas con 2FA (TOTP), recuperar contraseñas por correo y firmar permisos digitales (`JWT RS256`) para que el resto del sistema confíe en quién eres.

[![Java](https://img.shields.io/badge/Java-25%20LTS-orange?logo=openjdk)](https://openjdk.org/projects/jdk/25/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-brightgreen?logo=springboot)](https://spring.io/projects/spring-boot)
[![Auth](https://img.shields.io/badge/Security-Argon2id%20%2B%20RS256%20%2B%20TOTP-blue)](#arquitectura-de-seguridad)
[![OpenAPI](https://img.shields.io/badge/Swagger-OpenAPI%203.1-85EA2D?logo=swagger)](http://localhost:8082/swagger-ui.html)

---

## 🧭 Tabla de Contenidos

1. [¿Qué hace este repositorio y por qué está separado?](#-qué-hace-este-repositorio-y-por-qué-está-separado)
2. [Cómo interactúan los 3 repositorios (flujo real paso a paso)](#-cómo-interactúan-los-3-repositorios-flujo-real-paso-a-paso)
3. [Herramientas necesarias en tu computador](#-herramientas-necesarias-en-tu-computador)
4. [Guía paso a paso para levantar el proyecto en otro dispositivo](#-guía-paso-a-paso-para-levantar-el-proyecto-en-otro-dispositivo)
5. [Glosario de variables de entorno y buenas prácticas](#-glosario-de-variables-de-entorno-y-buenas-prácticas)
6. [Cómo probar recuperación de contraseña y 2FA en local](#-cómo-probar-recuperación-de-contraseña-y-2fa-en-local)
7. [Documentación interactiva (Swagger UI / OpenAPI)](#-documentación-interactiva-swagger-ui--openapi)
8. [Ambientes y URLs (Local, Pruebas y Producción)](#-ambientes-y-urls-local-pruebas-y-producción)
9. [Pruebas automatizadas y flujo Git](#-pruebas-automatizadas-y-flujo-git)
10. [Solución de problemas comunes (Troubleshooting)](#-solución-de-problemas-comunes-troubleshooting)

---

## 🎯 ¿Qué hace este repositorio y por qué está separado?

En una arquitectura profesional moderna, la **seguridad e identidad de usuarios** vive separada de la **lógica de negocio** (en nuestro caso, los partidos de fútbol). Este repositorio (**`pichanguinha-auth`**) existe para cumplir ese rol aislado:

| Repositorio | Qué hace | Puerto local | Base de datos |
| :--- | :--- | :---: | :--- |
| **[`pichanguinha-fc-web`](../pichanguinha-fc-web)** | La página web (React + TypeScript) que ve el usuario en su navegador. | `:5173` | Ninguna (solo memoria del navegador + cookie `HttpOnly`) |
| **`pichanguinha-auth`** *(este repo)* | Crea cuentas, verifica logins, emite JWT `RS256`, gestiona 2FA, sesiones activas y correos de recuperación. | `:8082` | `pichanguinha_auth` (aislada) |
| **[`pichanguinha-fc`](../pichanguinha-fc)** | API de fútbol en tiempo real (ligas, partidos en vivo SSE, tablas, líderes y equipos favoritos). | `:8080` | `pichanguinha_fc` (aislada) |

### ¿Por qué separarlo? (Beneficios claros)
1. **Aislamiento de secretos:** el servidor de fútbol (`pichanguinha-fc`) **nunca** toca contraseñas, códigos 2FA ni tokens de recuperación. Solo recibe un pase digital firmado (`JWT`) y lo verifica con una llave pública.
2. **Escalado e historial independientes:** puedes actualizar reglas de partidos o proveedores deportivos sin reiniciar ni poner en riesgo el inicio de sesión de los usuarios.
3. **Un solo punto de identidad:** si mañana agregas una app móvil u otro microservicio, todos usan el mismo servicio de autenticación sin duplicar tablas de usuarios.

---

## 🔄 Cómo interactúan los 3 repositorios (flujo real paso a paso)

```mermaid
flowchart LR
    Web["🌐 pichanguinha-fc-web<br/>React :5173 / www.pichanguinha.dev"]
    Auth["🔐 pichanguinha-auth<br/>Spring Boot :8082 / auth.pichanguinha.dev"]
    Core["⚽ pichanguinha-fc<br/>Spring Boot :8080 / api.pichanguinha.dev"]
    DbAuth[("🐘 PostgreSQL<br/>DB: pichanguinha_auth")]
    DbCore[("🐘 PostgreSQL<br/>DB: pichanguinha_fc")]
    Resend["✉️ Resend<br/>(mail.pichanguinha.dev)"]

    Web -->|"1. Login / Registro / 2FA / Refresh (Cookie HttpOnly)"| Auth
    Auth <-->|"Usuarios, Sesiones, 2FA TOTP, Reset Tokens"| DbAuth
    Auth -->|"Recuperación de clave (prod) / Log en consola (local)"| Resend
    Auth -.->|"2. Publica llave pública (/.well-known/jwks.json)"| Core
    Web -->|"3. Favoritos (Bearer JWT) + Partidos en vivo (SSE)"| Core
    Core <-->|"Partidos, Tablas, Equipos Favoritos"| DbCore
```

### ¿Qué pasa paso a paso cuando un usuario usa la app?
1. **Inicio de sesión:** la web (`:5173`) envía correo y contraseña a `pichanguinha-auth` (`:8082/api/v1/auth/login`).
2. **Validación segura:** `pichanguinha-auth` verifica la contraseña usando **`Argon2id`** (un algoritmo irreversible: nadie puede leer la contraseña real en la base de datos). Si la cuenta tiene **2FA** activo, devuelve un `challengeToken` temporal de 5 minutos hasta que el usuario ingrese su código de 6 dígitos.
3. **Entrega de llaves de sesión:** cuando el login se completa, `pichanguinha-auth` entrega dos cosas distintas:
   - Un **`accessToken` (JWT firmado con `RS256`)** que dura **15 minutos** y la web guarda solo en memoria RAM (no en `localStorage`).
   - Una **cookie `HttpOnly` (`pichanguinha_refresh`)** que dura **30 días**, invisible para JavaScript, para que no tengas que volver a escribir tu contraseña al recargar con `F5`.
4. **Uso de favoritos en el servidor de fútbol:** cuando marcas un club con estrella `★`, la web envía el `accessToken` a `pichanguinha-fc` (`:8080/api/v1/me/favorites/teams/{id}`).
5. **Verificación sin contraseña (`JWKS`):** `pichanguinha-fc` descarga la llave pública desde `http://localhost:8082/.well-known/jwks.json` (y la guarda en caché 10 minutos). Con esa llave matemática comprueba que el JWT fue emitido auténticamente por `pichanguinha-auth` sin tener que preguntarle usuario por usuario.

---

## 🛠️ Herramientas necesarias en tu computador

Para levantar este proyecto en cualquier máquina nueva (macOS, Windows o Linux) necesitas:

| Herramienta | Versión recomendada | ¿Para qué se usa? | Cómo instalar / verificar |
| :--- | :---: | :--- | :--- |
| **Git** | Cualquiera reciente | Clonar los repositorios y manejar ramas. | `git --version` |
| **Java (JDK)** | **25 LTS** | Compilar y ejecutar Spring Boot. *(Versiones menores como 17 o 21 fallarán al compilar).* | **macOS/Linux:** `sdk install java 25.0.5.1.2-amzn`<br/>**Windows:** `winget install EclipseAdoptium.Temurin.25.JDK`<br/>Verificar: `java -version` |
| **Docker** | Desktop / OrbStack / Engine | Levantar PostgreSQL 16 y Adminer en 1 comando sin instalar bases de datos a mano. | `docker --version` y `docker compose version` |
| **Node.js + npm** *(opcional)* | **20 LTS o superior** | Solo si también quieres levantar el frontend `pichanguinha-fc-web`. | `node -v` |
| **OpenSSL** *(opcional)* | Cualquiera | Generar llaves RSA-2048 o claves AES-256 fijas (en local **no es obligatorio** porque se autogeneran en memoria). | `openssl version` |

---

## 🚀 Guía paso a paso para levantar el proyecto en otro dispositivo

> **Recomendación de carpetas:** clona los 3 repositorios dentro de una misma carpeta llamada `pichanguinha/` para mantener exactamente la estructura esperada del ecosistema.

### Paso 1 — Clonar los repositorios en una carpeta común

<details open>
<summary><b>macOS / Linux (zsh / bash)</b> y <b>Windows (PowerShell)</b></summary>

```bash
mkdir pichanguinha && cd pichanguinha
git clone https://github.com/RGZRDEV/pichanguinha-fc.git
git clone https://github.com/RGZRDEV/pichanguinha-auth.git
git clone https://github.com/RGZRDEV/pichanguinha-fc-web.git
```

</details>

Al finalizar tendrás:
```text
pichanguinha/
├── pichanguinha-fc/       ← Incluye el docker-compose.yml de PostgreSQL compartido en local
├── pichanguinha-auth/     ← Este repositorio (puerto 8082)
└── pichanguinha-fc-web/   ← Frontend React (puerto 5173)
```

### Paso 2 — Levantar PostgreSQL y crear la base de datos `pichanguinha_auth`

El archivo `docker-compose.yml` vive en `pichanguinha-fc` y levanta un único contenedor `pichanguinha-postgres` (con la base `pichanguinha_fc`) más Adminer en `:8081`. Como **`pichanguinha-auth` usa su propia base aislada llamada `pichanguinha_auth`**, créala la primera vez dentro de ese mismo contenedor:

#### macOS / Linux (`Terminal`)
```bash
cd pichanguinha-fc
cp .env.example .env
docker compose up -d

# Esperar unos segundos a que Postgres quede "healthy" y crear la base aislada de auth:
docker exec -it pichanguinha-postgres psql -U pichanguinha -d pichanguinha_fc -c "CREATE DATABASE pichanguinha_auth;"
```

#### Windows (`PowerShell`)
```powershell
cd pichanguinha-fc
Copy-Item .env.example .env
docker compose up -d

# Crear la base aislada pichanguinha_auth (solo la primera vez):
docker exec -it pichanguinha-postgres psql -U pichanguinha -d pichanguinha_fc -c "CREATE DATABASE pichanguinha_auth;"
```

> 💡 **¿Cómo verificar que quedó creada?** Ejecuta `docker exec -it pichanguinha-postgres psql -U pichanguinha -d pichanguinha_fc -c "\l"`. Deberías ver tanto `pichanguinha_fc` como `pichanguinha_auth` en la lista. *(Si ya la habías creado antes, verás `ERROR: database "pichanguinha_auth" already exists`, lo cual es normal y puedes ignorarlo).*

### Paso 3 — Configurar `.env` y levantar `pichanguinha-auth`

Spring Boot lee automáticamente el archivo `.env` ubicado en la raíz del proyecto gracias a la línea `spring.config.import=optional:file:.env[.properties]` de `application.properties`. **No necesitas exportar variables manualmente en la terminal.**

#### macOS / Linux
```bash
cd ../pichanguinha-auth
cp .env.example .env
./gradlew bootRun
```

#### Windows (`PowerShell`)
```powershell
cd ..\pichanguinha-auth
Copy-Item .env.example .env
.\gradlew.bat bootRun
```

En unos segundos verás en consola el log:
`Started PichanguinhaAuthApplication in ... seconds` en el puerto **`8082`** y Flyway habrá creado las 4 tablas automáticamente (`users`, `refresh_tokens`, `password_reset_tokens`, `user_recovery_codes`).

### Paso 4 — Verificar que todo respondió bien

Abre tu navegador o ejecuta en otra terminal:
1. **Salud del servicio:**
   ```bash
   curl http://localhost:8082/api/v1/health
   ```
   Debe responder `"status": "UP"`, `"service": "pichanguinha-auth"`, `"algorithm": "RS256"`.
2. **Llave pública JWKS (la que lee `pichanguinha-fc`):**
   ```bash
   curl http://localhost:8082/.well-known/jwks.json
   ```
   Debe responder un JSON con `"keys": [{ "kty": "RSA", "alg": "RS256", ... }]`.
3. **Swagger UI interactivo:** abre `http://localhost:8082/swagger-ui.html`.

> ⏭️ **Siguiente paso para ver toda la app funcionando:** abre otras dos terminales siguiendo la guía de [`pichanguinha-fc`](../pichanguinha-fc/README.md) (puerto `8080`) y [`pichanguinha-fc-web`](../pichanguinha-fc-web/README.md) (puerto `5173`).

---

## ⚙️ Glosario de variables de entorno y buenas prácticas

### Reglas de manejo seguro
- ❌ **NUNCA subas `.env` a Git:** está bloqueado en `.gitignore`. Solo se commitean plantillas `.env.example` / `.env.production.example`.
- ❌ **NUNCA reutilices claves de desarrollo en Producción:** en producción debes generar llaves propias con `openssl` y guardarlas en los secretos de Railway.
- ✅ **Permite arranque sin fricción en local:** en `.env.example`, si dejas `APP_JWT_PRIVATE_KEY_PEM` y `APP_JWT_PUBLIC_KEY_PEM` vacíos, el servicio autogenera un par RSA-2048 efímero en memoria al arrancar *(nota: al reiniciar el servidor en ese modo, los tokens emitidos antes caducan).*

### Tabla completa de variables

| Variable | ¿Qué hace y para qué sirve? | Valor en Local (`.env.example`) | Valor en Producción (Railway) | ¿Secreta? |
| :--- | :--- | :--- | :--- | :---: |
| `SERVER_PORT` | Puerto HTTP donde escucha este servicio. | `8082` | Railway inyecta `PORT` | No |
| `DB_URL` | Cadena JDBC hacia PostgreSQL (`pichanguinha_auth`). | `jdbc:postgresql://localhost:5432/pichanguinha_auth` | `jdbc:postgresql://${PGHOST}:${PGPORT}/${PGDATABASE}` | No |
| `DB_USERNAME` | Usuario de PostgreSQL. | `pichanguinha` | `${PGUSER}` de `PostgresAuth` | Sí |
| `DB_PASSWORD` | Contraseña de PostgreSQL. En local debe coincidir con `pichanguinha-fc/.env`. | `pichanguinha_dev_pwd` | `${PGPASSWORD}` de `PostgresAuth` | **Sí** |
| `APP_JWT_KEY_ID` | Etiqueta `kid` incluida en el header del JWT y en `/.well-known/jwks.json`. | `pichanguinha-auth-dev-1` | `pichanguinha-auth-prod-1` | No |
| `APP_JWT_ISSUER` | Emisor del token (claim `iss`). Debe coincidir con `APP_AUTH_ISSUER` en `pichanguinha-fc`. | `pichanguinha-auth` | `pichanguinha-auth` | No |
| `APP_JWT_AUDIENCE` | Destinatario del token (claim `aud`). Debe coincidir con `APP_AUTH_AUDIENCE` en `pichanguinha-fc`. | `pichanguinha-fc` | `pichanguinha-fc` | No |
| `APP_JWT_PRIVATE_KEY_PEM` | Llave privada RSA PKCS#8 usada para **firmar** los JWT. | *(vacío = efímera en memoria)* | Clave generada con `openssl` en una línea (`\n`) | **Crítica** |
| `APP_JWT_PUBLIC_KEY_PEM` | Llave pública RSA X.509 expuesta en `/.well-known/jwks.json`. | *(vacío = efímera en memoria)* | Llave pública pareja de la privada | No |
| `APP_TOTP_ENCRYPTION_KEY` | Clave AES-256 (32 bytes Base64) que cifra en DB los secretos 2FA TOTP. **Debe tener exactamente 32 bytes tras decodificar.** | Valor demo incluido en `.env.example` | `openssl rand -base64 32` | **Crítica** |
| `APP_JWT_ACCESS_TTL_MINUTES` | Duración en minutos del Access Token JWT. | `15` | `15` | No |
| `APP_REFRESH_TOKEN_TTL_DAYS` | Duración en días de la cookie de sesión persistente. | `30` | `30` | No |
| `APP_REFRESH_GRACE_SECONDS` | Ventana de tolerancia (en seg.) ante dos pestañas haciendo `/refresh` al mismo tiempo. | `10` | `10` | No |
| `APP_AUTH_COOKIE_SECURE` | Exige HTTPS para enviar la cookie `pichanguinha_refresh`. **En local HTTP debe ser `false`**, si no el navegador ignora la cookie. | `false` | **`true`** | No |
| `APP_AUTH_COOKIE_SAME_SITE` | Protección CSRF para la cookie (`Lax`, `Strict`, `None`). | `Lax` | `Lax` (si usa proxy same-origin) o `None` (cross-site HTTPS) | No |
| `APP_AUTH_COOKIE_PATH` | Ruta donde el navegador envía la cookie automáticamente. | `/api/v1/auth` | `/api/v1/auth` | No |
| `APP_CORS_ALLOWED_ORIGINS` | Lista separada por comas de dominios web autorizados a enviar peticiones + cookies. | `http://localhost:5173` | `https://www.pichanguinha.dev,https://pichanguinha.dev` | No |
| `APP_FRONTEND_BASE_URL` | URL base con la que se construye el enlace del correo `/reset-password?token=...`. | `http://localhost:5173` | `https://www.pichanguinha.dev` | No |
| `APP_BOOTSTRAP_ADMIN_EMAIL` | Si un usuario se registra con este correo, recibe rol `ADMIN` automáticamente. | *(vacío)* | Tu correo de admin (opcional) | No |
| `APP_MAIL_PROVIDER` | `log` imprime correos en consola; `resend` envía correos reales vía HTTPS. | `log` | `resend` | No |
| `APP_MAIL_RESEND_API_KEY` | API Key de Resend (solo envío). Requerida únicamente cuando `APP_MAIL_PROVIDER=resend`. | *(vacío)* | `re_...` | **Sí** |
| `APP_MAIL_FROM` | Remitente visible en el correo (debe pertenecer al dominio verificado en Resend). | `no-reply@localhost` | `Pichanguinha FC <no-reply@mail.pichanguinha.dev>` | No |
| `APP_SWAGGER_ENABLED` | Activa `/swagger-ui.html` y `/v3/api-docs`. | `true` | `false` por defecto (ver `application-prod.properties`) | No |

<details>
<summary><b>🔑 Opcional: cómo generar llaves RSA y AES fijas con OpenSSL (para Staging o Producción)</b></summary>

```bash
# 1) Generar par RSA-2048 (PKCS#8) y formatear con \n literales para pegarlo en Railway / .env:
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out private.pem
openssl rsa -pubout -in private.pem -out public.pem
awk 'NF {sub(/\r/, ""); printf "%s\\n",$0;}' private.pem   # -> valor para APP_JWT_PRIVATE_KEY_PEM
awk 'NF {sub(/\r/, ""); printf "%s\\n",$0;}' public.pem    # -> valor para APP_JWT_PUBLIC_KEY_PEM

# 2) Generar clave AES-256 (32 bytes Base64) para 2FA:
openssl rand -base64 32                                    # -> valor para APP_TOTP_ENCRYPTION_KEY

# 3) IMPORTANTE: borra private.pem del disco cuando termines de copiarla.
rm -f private.pem public.pem
```

</details>

---

## 🧪 Cómo probar recuperación de contraseña y 2FA en local

- **Recuperar contraseña sin cuenta de correo:** con `APP_MAIL_PROVIDER=log`, al enviar el formulario en `/forgot-password`, mira la consola donde corre `./gradlew bootRun`. Aparecerá un bloque `[LOCAL EMAIL]` con el enlace directo `http://localhost:5173/reset-password?token=...`. Cópialo y ábrelo en tu navegador.
- **Verificación en dos pasos (2FA):** inicia sesión, ve a `/perfil`, haz clic en activar 2FA, escanea el código QR (dibujado localmente en el navegador) con Google Authenticator / 1Password / Authy, ingresa los 6 dígitos y guarda los 8 códigos de respaldo `XXXX-XXXX`.

---

## 📘 Documentación interactiva (Swagger UI / OpenAPI)

| Endpoint | Descripción |
| :--- | :--- |
| **`http://localhost:8082/swagger-ui.html`** | Interfaz visual interactiva para probar registro, login, 2FA, sesiones y admin. |
| **`http://localhost:8082/v3/api-docs`** | Contrato OpenAPI 3 en JSON (esquemas de todos los DTOs y respuestas RFC 7807). |

### Cómo autenticarte dentro de Swagger UI
1. Ejecuta **`POST /api/v1/auth/register`** o **`POST /api/v1/auth/login`**.
   *(Si la cuenta tiene 2FA activo, toma el `challengeToken` y llama luego a `POST /api/v1/auth/2fa/verify`)*.
2. De la respuesta JSON, copia el valor del campo **`accessToken`**.
3. Haz clic en el botón verde **Authorize** (arriba a la derecha), pega el token dentro de **`BearerAuth`** (sin escribir `Bearer `) y confirma.
4. Ya puedes ejecutar endpoints bajo **`User Profile & Sessions`**, **`Two-Factor Authentication (2FA)`** y **`Admin — User Management`**.

> ⚠️ **Nota sobre Producción:** por seguridad, `application-prod.properties` deja `APP_SWAGGER_ENABLED=false` por defecto. Si quieres abrir `https://auth.pichanguinha.dev/swagger-ui.html` temporalmente para inspeccionar endpoints en producción, agrega `APP_SWAGGER_ENABLED=true` en las variables de Railway y luego vuelve a dejarlo en `false`.

---

## 🌍 Ambientes y URLs (Local, Pruebas y Producción)

| Ambiente | Rama Git | URL de Auth API | Swagger UI | Base de datos | Correo |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **1. Local (tu dispositivo)** | `feat/*`, `fix/*`, `docs/*` | `http://localhost:8082` | [`localhost:8082/swagger-ui.html`](http://localhost:8082/swagger-ui.html) | Docker `pichanguinha_auth` | `log` (en consola) |
| **2. Pruebas / Staging** | **`develop`** | URL de Railway `staging` | Habilitado (`APP_SWAGGER_ENABLED=true`) | `PostgresAuthStaging` | `log` |
| **3. Producción** | **`main`** (tags `vX.Y.Z`) | `https://auth.pichanguinha.dev` | Deshabilitado salvo `APP_SWAGGER_ENABLED=true` | `PostgresAuth` (Railway) | **Resend** (`mail.pichanguinha.dev`) |

📖 **Guías detalladas relacionadas:**
- [Aislamiento de Entornos y Flujo de Promoción (`docs/ENVIRONMENTS.md`)](./docs/ENVIRONMENTS.md)
- [Guía de Despliegue a Railway + Resend + Cloudflare (`DEPLOY.md`)](./DEPLOY.md)
- [Historial de Versiones (`CHANGELOG.md`)](./CHANGELOG.md)

---

## ✅ Pruebas automatizadas y flujo Git

```bash
# Ejecutar toda la suite unitaria y de integración (H2 en memoria + MockMvc + Argon2id + AES-256 + OpenAPI):
./gradlew test
```

En Windows:
```powershell
.\gradlew.bat test
```

El flujo oficial de trabajo en este proyecto es:
`rama feat/* o fix/* o docs/* desde develop` → `./gradlew test` en verde → merge `--no-ff` a `develop` (Staging) → merge `--no-ff` a `main` + tag SemVer anotado `vX.Y.Z` (Producción).

---

## 🛟 Solución de problemas comunes (Troubleshooting)

| Síntoma / Error | Causa probable | Solución |
| :--- | :--- | :--- |
| `Unsupported class file major version` o error al compilar Gradle | Estás ejecutando con Java 17 o 21 en lugar de **Java 25**. | Verifica con `java -version` y activa JDK 25 (`sdk use java 25.0.5.1.2-amzn` o ajusta `JAVA_HOME`). |
| `FATAL: database "pichanguinha_auth" does not exist` | Levantaste Docker desde `pichanguinha-fc`, que solo crea `pichanguinha_fc`. | Ejecuta `docker exec -it pichanguinha-postgres psql -U pichanguinha -d pichanguinha_fc -c "CREATE DATABASE pichanguinha_auth;"`. |
| `password authentication failed for user "pichanguinha"` | La contraseña en `pichanguinha-auth/.env` (`DB_PASSWORD`) no coincide con `POSTGRES_PASSWORD` de `pichanguinha-fc/.env`. | Asegúrate de que ambas tengan exactamente el mismo valor (`pichanguinha_dev_pwd` en local). |
| `Web server failed to start. Port 8082 was already in use` | Ya hay otra instancia de `pichanguinha-auth` corriendo en segundo plano. | Cierra el proceso anterior o cambia `SERVER_PORT` en `.env` (y actualiza `VITE_AUTH_API_BASE_URL` y `APP_AUTH_JWKS_URL`). |
| La sesión se pierde al recargar con `F5` en local | Pusiste `APP_AUTH_COOKIE_SECURE=true` corriendo sobre `http://localhost` (sin HTTPS). | En local HTTP usa `APP_AUTH_COOKIE_SECURE=false` y `APP_CORS_ALLOWED_ORIGINS=http://localhost:5173`. |
| `404` al entrar a `/swagger-ui.html` en Producción | En `prod`, `APP_SWAGGER_ENABLED` es `false` por defecto. | Comportamiento esperado por seguridad. En local siempre está activo; en prod solo si defines `APP_SWAGGER_ENABLED=true`. |
