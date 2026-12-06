# AGENTS.md — `pichanguinha-auth` (Auth & Identity Service)

Contexto y reglas permanentes del repositorio **Pichanguinha Auth Service** para trabajar de forma consistente en **macOS** y **Windows**.

## Resumen del Proyecto

Microservicio dedicado de autenticación, identidad, sesiones persistentes, recuperación de contraseña y autenticación en dos pasos (2FA TOTP) para el ecosistema Pichanguinha FC:

- **Frontend asociado:** repositorio hermano `pichanguinha-fc-web` (React 19 + React Router v7 + TypeScript en Vercel).
- **Resource Server asociado:** repositorio hermano `pichanguinha-fc` (API de marcadores en vivo, tablas y favoritos, que valida los JWT emitidos aquí de forma stateless vía `/.well-known/jwks.json`).
- **Producción:** Railway (`Dockerfile` multi-stage + PostgreSQL 16 en base/schema aislado `pichanguinha_auth`).

## Stack y Estándares de Seguridad

- **Runtime / Framework:** Java 25, Spring Boot `4.2.x` (Spring Framework 7 / Spring Security 7), Gradle Wrapper.
- **Persistencia:** Spring Data JPA + Hibernate (`ddl-auto=validate`, `open-in-view=false`) + Flyway (`src/main/resources/db/migration/V1__init_auth_schema.sql`), usando **`UUID`** para `users.id`.
- **Hashing de contraseñas y códigos de respaldo:** **`Argon2id`** (`Argon2PasswordEncoder` vía `org.bouncycastle:bcprov-jdk18on`).
- **Tokens:**
  - **Access JWT (`RS256`):** vida corta (`15 min`), firmado con clave privada RSA y verificable públicamente mediante **`GET /.well-known/jwks.json`** (`nimbus-jose-jwt`, con `kid`).
  - **Refresh Tokens opacos:** `SecureRandom` de 32 bytes, almacenados solo como hash **`SHA-256`** en `refresh_tokens`, entregados en cookie **`HttpOnly; Secure; SameSite=Lax`**, con rotación en cada uso, ventana de gracia breve ante microcortes de red y detección de reuso por `family_id`.
- **2FA TOTP (RFC 6238):** secretos Base32 cifrados en reposo con **`AES-256-GCM`**.
- **Correos de recuperación:** interfaz `EmailSender` (`LoggingEmailSender` en local/tests y `ResendEmailSender` HTTPS en producción).

## Comandos Multiplataforma (cuando se complete Fase 2)

- **Tests:**
  - macOS / Linux: `./gradlew test`
  - Windows (PowerShell/CMD): `.\gradlew.bat test`
- **Ejecutar en desarrollo:**
  - macOS / Linux: `./gradlew bootRun`
  - Windows: `.\gradlew.bat bootRun`

## Convenciones y Reglas Obligatorias

1. **Ramas Git y Versionado:**
   - Nunca desarrollar features directo sobre `main`. Trabajar en ramas descriptivas (`feat/*`, `fix/*`, `chore/*`) creadas desde `develop`.
   - Integrar a `develop` y `main` con `--no-ff` solo tras pasar todas las pruebas, etiquetando releases estables en `main` con tags SemVer anotados `vMAJOR.MINOR.PATCH`.
2. **Estilo y persistencia:**
   - Usar Java `record` para DTOs y propiedades inmutables (sin Lombok).
   - Mantener `spring.jpa.open-in-view=false` y `spring.jpa.hibernate.ddl-auto=validate`; todo cambio de esquema debe ir en una nueva migración Flyway `V<n>__*.sql` (nunca editar migraciones ya aplicadas).
3. **Seguridad y portabilidad:**
   - **Nunca commitear `.env`, claves privadas (`*.pem`, `*.key`, `*.p12`), API keys ni credenciales.** Actualizar `.env.example` y `.env.production.example` cuando se agreguen variables.
   - Mantener finales de línea `LF` (excepto `*.bat`/`*.cmd` en `CRLF`) y usar siempre **rutas relativas** en documentación (`docs/`).

## Continuidad entre Equipos (macOS ↔ Windows)

- Al iniciar o retomar trabajo en otro equipo, leer primero `docs/HANDOFF.md` y revisar `git status` + `git log -n 5`.
- Mantener actualizado `docs/HANDOFF.md` tras cada hito relevante.
