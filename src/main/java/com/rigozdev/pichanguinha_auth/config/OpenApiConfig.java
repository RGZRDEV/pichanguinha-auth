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

								### Arquitectura y Seguridad
								- **Hashing irreversible de contraseñas:** `Argon2id` (`defaultsForSpringSecurity_v5_8`) con salt aleatorio único por usuario; ni administradores ni DB pueden recuperar claves en texto plano.
								- **Tokens de acceso JWT (`RS256`):** firmados con llave privada RSA-2048 (TTL 15 min) y verificables sin estado por Resource Servers (como `pichanguinha-fc`) mediante `GET /.well-known/jwks.json`.
								- **Sesiones persistentes (`RefreshCookie`):** refresh tokens opacos almacenados como hash `SHA-256`, entregados en cookie `HttpOnly; SameSite=Lax` con rotación en cada `/refresh` y detección automática de robo por `family_id`.
								- **Verificación en dos pasos (2FA TOTP):** algoritmo RFC 6238 (6 dígitos, paso 30 s, ventana ±1), secretos cifrados en reposo con `AES-256-GCM`, 8 códigos de respaldo `XXXX-XXXX` hasheados con `Argon2id` y `challengeToken` temporal (5 min, bloqueado en `/api/v1/me/**`).
								- **Recuperación de contraseña:** enlaces de un solo uso (30 min, `SHA-256`) enviados vía **Resend** en producción (`mail.pichanguinha.dev`) o impresos en consola en desarrollo local, con respuesta genérica anti-enumeración y revocación inmediata de todas las sesiones activas al restablecer.
								- **Rate Limiting & Errores:** límite estricto por IP en `/api/v1/auth/**` y respuestas estandarizadas **RFC 7807 (`application/problem+json`)**.
								"""))
				.servers(List.of(
						new Server().url("/").description("Servidor actual (auto-detectado: Local, Staging o Producción)"),
						new Server().url("https://auth.pichanguinha.dev").description("Producción (Railway)"),
						new Server().url("http://localhost:8082").description("Desarrollo Local")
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
