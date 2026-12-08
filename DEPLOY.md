# Guía de Despliegue — `pichanguinha-auth` (Railway + PostgreSQL + Resend + Cloudflare)

> **Seguridad:** nunca subas archivos `.env` ni claves reales `.pem`/`.key` al repositorio. Todas las claves criptográficas deben cargarse únicamente como variables de entorno en Railway.

---

## 1. Base de Datos Dedicada en Railway (`PostgresAuth`)

En el proyecto de Railway crea un servicio **PostgreSQL dedicado** (recomendado nombrarlo `PostgresAuth`) completamente separado del `Postgres` de partidos (`pichanguinha-fc`).
Flyway ejecutará automáticamente `src/main/resources/db/migration/V1__init_auth_schema.sql` al iniciar.

---

## 2. Generación de Claves Criptográficas de Producción

Ejecuta estos comandos en tu terminal (macOS/Linux) para generar un par **RSA-2048** estático y una clave **AES-256** (32 bytes) sin guardar secretos en el repositorio:

```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out /tmp/jwt_private.pem
openssl pkey -in /tmp/jwt_private.pem -pubout -out /tmp/jwt_public.pem

# Base64 de clave privada PKCS8 -> APP_JWT_PRIVATE_KEY_PEM
base64 < /tmp/jwt_private.pem | tr -d '\n'; echo ""

# Base64 de clave pública X.509 -> APP_JWT_PUBLIC_KEY_PEM
base64 < /tmp/jwt_public.pem | tr -d '\n'; echo ""

# Clave AES-256 en Base64 -> APP_TOTP_ENCRYPTION_KEY
openssl rand -base64 32

# Limpiar temporales locales tras copiar en Railway
rm -f /tmp/jwt_private.pem /tmp/jwt_public.pem
```

> `RsaKeyProvider` acepta las claves PEM tanto con `\n` escapados como codificadas en Base64 en una sola línea.

---

## 3. Dominio de Correo en Resend (`mail.pichanguinha.dev`)

1. Crea una cuenta en [Resend](https://resend.com) y agrega el subdominio `mail.pichanguinha.dev`.
2. Registra en Cloudflare DNS los registros SPF/DKIM/MX indicados por Resend (en modo **Solo DNS / nube gris**) y verifica el dominio.
3. Agrega opcionalmente un registro DMARC (`TXT`, nombre `_dmarc.mail`, valor `v=DMARC1; p=none;`).
4. Crea una API Key con permiso **Sending access** restringida a `mail.pichanguinha.dev`.

---

## 4. Variables de Entorno en Railway (`pichanguinha-auth`)

Referencia completa en [`.env.production.example`](./.env.production.example):

```env
DB_URL=jdbc:postgresql://${{PostgresAuth.PGHOST}}:${{PostgresAuth.PGPORT}}/${{PostgresAuth.PGDATABASE}}
DB_USERNAME=${{PostgresAuth.PGUSER}}
DB_PASSWORD=${{PostgresAuth.PGPASSWORD}}

APP_AUTH_REQUIRE_STATIC_KEYS=true
APP_JWT_KEY_ID=pichanguinha-auth-prod-1
APP_JWT_ISSUER=pichanguinha-auth
APP_JWT_AUDIENCE=pichanguinha-fc
APP_JWT_PRIVATE_KEY_PEM=<base64_o_pem_rsa_privada>
APP_JWT_PUBLIC_KEY_PEM=<base64_o_pem_rsa_publica>
APP_TOTP_ENCRYPTION_KEY=<clave_aes_256_base64>
APP_TOTP_ISSUER=Pichanguinha FC

APP_AUTH_COOKIE_SECURE=true
APP_AUTH_COOKIE_SAME_SITE=Lax
APP_AUTH_COOKIE_PATH=/api/v1/auth
APP_CORS_ALLOWED_ORIGINS=https://pichanguinha.dev,https://www.pichanguinha.dev,https://pichanguinha-fc-web.vercel.app
APP_FRONTEND_BASE_URL=https://www.pichanguinha.dev
APP_BOOTSTRAP_ADMIN_EMAIL=<tu_correo_admin_inicial>

APP_MAIL_PROVIDER=resend
APP_MAIL_RESEND_API_KEY=<resend_api_key>
APP_MAIL_FROM=Pichanguinha FC <no-reply@mail.pichanguinha.dev>
```

---

## 5. Networking en Railway y DNS en Cloudflare

1. En **Railway → `pichanguinha-auth` → Settings → Networking**, añade el Custom Domain **`auth.pichanguinha.dev`** apuntando al puerto **`8082`** (el puerto por defecto configurado en `src/main/resources/application.properties` cuando `PORT` no lo sobreescribe; verifica el log `Tomcat started on port ...`).
2. En **Cloudflare → DNS → Registros**, crea el `CNAME` (`auth` → destino Railway) y el `TXT` de verificación con **Estado de proxy = Solo DNS (nube gris)** para evitar doble terminación SSL.

---

## 6. Verificación Post-Despliegue

- `GET https://auth.pichanguinha.dev/api/v1/health` → `status: "UP"`, `algorithm: "RS256"`.
- `GET https://auth.pichanguinha.dev/.well-known/jwks.json` → expone clave pública sin campo privado `d`.
- `GET https://auth.pichanguinha.dev/swagger-ui.html` → muestra OpenAPI interactivo.
- Conectar `pichanguinha-fc` configurando `APP_AUTH_JWKS_URL=https://auth.pichanguinha.dev/.well-known/jwks.json`.
