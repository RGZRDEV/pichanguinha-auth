package com.rigozdev.pichanguinha_auth.config;

import com.rigozdev.pichanguinha_auth.security.RefreshCookieHelper;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

	public static final String BEARER_AUTH_SCHEME = "BearerAuth";
	public static final String REFRESH_COOKIE_SCHEME = "RefreshCookie";

	@Bean
	public OpenAPI authOpenApi(ObjectProvider<BuildProperties> buildPropertiesProvider) {
		BuildProperties buildProperties = buildPropertiesProvider.getIfAvailable();
		String appVersion = buildProperties != null && buildProperties.getVersion() != null
				? buildProperties.getVersion()
				: "dev";

		return new OpenAPI()
				.info(new Info()
						.title("Pichanguinha Auth API")
						.version(appVersion)
						.contact(new Contact()
								.name("Pichanguinha FC")
								.url("https://www.pichanguinha.dev"))
						.description("""
								Microservicio dedicado de **identidad, autenticación, sesiones persistentes, 2FA TOTP y recuperación de contraseñas** para el ecosistema **Pichanguinha FC**.

								### Rol en el ecosistema de 3 repositorios
								- **`pichanguinha-fc-web`** (React): consume estos endpoints (`/api/v1/auth/**`, `/api/v1/me/**`) para registrar usuarios, iniciar sesión, persistir la sesión tras recargar con `F5` (usando la cookie `HttpOnly`), configurar 2FA y administrar usuarios.
								- **`pichanguinha-auth`** (este servicio, puerto `8082`): es el único dueño de contraseñas, sesiones, tokens de recuperación y secretos TOTP, almacenados en su propia base aislada (`pichanguinha_auth`).
								- **`pichanguinha-fc`** (Core fútbol, puerto `8080`): no consulta esta base de datos; valida los Access Tokens JWT descargando periódicamente la llave pública desde `GET /.well-known/jwks.json`.

								### Cómo probar esta API desde Swagger UI (paso a paso)
								1. **Elige el servidor correcto** en el desplegable **Servers** justo arriba: `/` envía peticiones al mismo host donde abriste esta página (recomendado), `http://localhost:8082` apunta a tu máquina local y `https://auth.pichanguinha.dev` apunta a producción.
								2. **Inicia sesión o regístrate**: ejecuta `POST /api/v1/auth/register` o `POST /api/v1/auth/login`. Si tu cuenta tiene 2FA activo, completa `POST /api/v1/auth/2fa/verify` enviando el `challengeToken` recibido junto al código de 6 dígitos de tu app autenticadora.
								3. **Autoriza tu sesión en Swagger**: copia el campo `accessToken` de la respuesta JSON, haz clic en el botón verde **Authorize** (arriba a la derecha), pega el token dentro de **`BearerAuth`** (sin escribir la palabra `Bearer`) y presiona **Authorize**.
								4. **Prueba endpoints protegidos**: ya puedes llamar a `GET /api/v1/me/profile`, `GET /api/v1/me/sessions`, `POST /api/v1/me/2fa/setup` o `GET /api/v1/admin/users` (si tu usuario tiene rol `ADMIN`).

								> **Nota de Producción (`prod`):** por seguridad, en producción Swagger UI y `/v3/api-docs` están deshabilitados por defecto (`APP_SWAGGER_ENABLED=false`). Si necesitas habilitarlo temporalmente en Railway, define `APP_SWAGGER_ENABLED=true` en las variables del servicio.

								### Arquitectura y Seguridad
								- **Hashing irreversible de contraseñas:** `Argon2id` (`defaultsForSpringSecurity_v5_8`) con salt aleatorio único por usuario; ni administradores ni la base de datos pueden ver claves en texto plano.
								- **Access Tokens JWT (`RS256`):** firmados con llave privada RSA-2048 (TTL 15 min) y verificables sin estado mediante `GET /.well-known/jwks.json`.
								- **Sesiones persistentes (`RefreshCookie`):** refresh tokens opacos almacenados como hash `SHA-256`, entregados en cookie `HttpOnly; SameSite=Lax` (`pichanguinha_refresh`), con rotación en cada `/refresh` y detección automática de robo por `family_id`.
								- **Verificación en dos pasos (2FA TOTP):** algoritmo RFC 6238 (6 dígitos, paso 30 s, ventana ±1), secretos cifrados en reposo con `AES-256-GCM`, 8 códigos de respaldo `XXXX-XXXX` hasheados con `Argon2id` y `challengeToken` temporal (5 min, bloqueado en `/api/v1/me/**`).
								- **Recuperación de contraseña:** enlaces de un solo uso (30 min, `SHA-256`) enviados vía **Resend** en producción (`mail.pichanguinha.dev`) o impresos en consola `[LOCAL EMAIL]` en desarrollo local, con respuesta genérica anti-enumeración y revocación de sesiones al restablecer.
								- **Rate Limiting & Errores:** límite estricto por IP en `/api/v1/auth/**` y respuestas estándar **RFC 7807 (`application/problem+json`)**.
								"""))
				.servers(List.of(
						new Server().url("/").description("Servidor actual (auto-detectado: Local, Staging o Producción)"),
						new Server().url("https://auth.pichanguinha.dev").description("Producción — Railway (dominio personalizado, requiere APP_SWAGGER_ENABLED=true)"),
						new Server().url("http://localhost:8082").description("Desarrollo Local — Gradle bootRun (puerto 8082)")
				))
				.components(new Components()
						.addSecuritySchemes(BEARER_AUTH_SCHEME, new SecurityScheme()
								.type(SecurityScheme.Type.HTTP)
								.scheme("bearer")
								.bearerFormat("JWT")
								.description("Access Token JWT RS256 obtenido tras `/api/v1/auth/login`, `/register`, `/2fa/verify` o `/refresh`."))
						.addSecuritySchemes(REFRESH_COOKIE_SCHEME, new SecurityScheme()
								.type(SecurityScheme.Type.APIKEY)
								.in(SecurityScheme.In.COOKIE)
								.name(RefreshCookieHelper.COOKIE_NAME)
								.description("Cookie `HttpOnly; SameSite=Lax` administrada automáticamente por el navegador en `/api/v1/auth/**`.")));
	}
}
