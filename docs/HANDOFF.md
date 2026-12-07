# Session Handoff — `pichanguinha-auth`

> Documento vivo de continuidad entre **MacBook (macOS)** y **PC de escritorio (Windows)**. Mantener siempre rutas relativas y sin credenciales.

## Estado Actual

- **Última actualización:** 2026-12-06 (desde macOS)
- **Estado de Git:**
  - Rama activa: `develop` (sincronizada con `origin/develop` y `main`)
  - Última release estable en `main`: **`v0.2.0`**
  - Ramas publicadas en GitHub: `feat/auth-service-core`, `feat/recovery-and-2fa`
- **Último hito:** Release **`v0.2.0`** completando la **Fase 5** (`feat/recovery-and-2fa`): recuperación de contraseña (`LoggingEmailSender` + `ResendEmailSender`, SHA-256 con revocación de sesiones) y 2FA TOTP RFC 6238 cifrado con AES-256-GCM + 8 códigos de respaldo Argon2id + challenge token JWT (`8/8` tests en verde).

## Próximo Paso Exacto

- Verificar en producción (Railway + Vercel): configurar `APP_JWT_PRIVATE_KEY_PEM`, `APP_TOTP_ENCRYPTION_KEY`, `APP_MAIL_PROVIDER=resend` + `APP_MAIL_RESEND_API_KEY`, y proxy `/auth-api/:path*` en `vercel.json`.
