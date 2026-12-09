package com.rigozdev.pichanguinha_auth.controller;

import com.rigozdev.pichanguinha_auth.config.OpenApiConfig;
import com.rigozdev.pichanguinha_auth.dto.AuthTokenResponse;
import com.rigozdev.pichanguinha_auth.dto.ForgotPasswordRequest;
import com.rigozdev.pichanguinha_auth.dto.LoginRequest;
import com.rigozdev.pichanguinha_auth.dto.MessageResponse;
import com.rigozdev.pichanguinha_auth.dto.RegisterRequest;
import com.rigozdev.pichanguinha_auth.dto.ResetPasswordRequest;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorVerifyRequest;
import com.rigozdev.pichanguinha_auth.security.AuthPrincipal;
import com.rigozdev.pichanguinha_auth.security.RefreshCookieHelper;
import com.rigozdev.pichanguinha_auth.service.AuthService;
import com.rigozdev.pichanguinha_auth.service.AuthService.AuthSessionResult;
import com.rigozdev.pichanguinha_auth.service.PasswordRecoveryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(
		name = "Authentication & Recovery",
		description = "Registro, inicio de sesión, desafío 2FA, rotación de cookies HttpOnly, cierre de sesiones y recuperación de contraseñas (sujetos a rate limit estricto por IP)."
)
public class AuthController {

	private final AuthService authService;
	private final PasswordRecoveryService passwordRecoveryService;
	private final RefreshCookieHelper cookieHelper;

	public AuthController(
			AuthService authService,
			PasswordRecoveryService passwordRecoveryService,
			RefreshCookieHelper cookieHelper
	) {
		this.authService = authService;
		this.passwordRecoveryService = passwordRecoveryService;
		this.cookieHelper = cookieHelper;
	}

	@PostMapping("/register")
	@Operation(
			summary = "Registrar una nueva cuenta de usuario",
			description = """
					**Finalidad:** crear una cuenta nueva desde la página `/register` de la web e iniciar sesión automáticamente.
					**Qué hace por dentro:** valida fortaleza de contraseña (10+ caracteres, mayúscula, minúscula y dígito/símbolo), la hashea con **Argon2id** (irreversible), asigna rol `USER` (o `ADMIN` si el correo coincide con `APP_BOOTSTRAP_ADMIN_EMAIL`), entrega el Access JWT `RS256` en el cuerpo JSON y fija la cookie `HttpOnly` `pichanguinha_refresh` (30 días) en el navegador.
					**Efecto:** el usuario queda autenticado inmediatamente tanto en memoria (`accessToken`) como de forma persistente ante recargas `F5`.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "201", description = "Cuenta creada e inicio de sesión emitido"),
			@ApiResponse(responseCode = "400", description = "Datos inválidos o contraseña débil (ProblemDetail RFC 7807)"),
			@ApiResponse(responseCode = "409", description = "Correo o nombre de usuario ya registrado"),
			@ApiResponse(responseCode = "429", description = "Límite de peticiones de autenticación excedido")
	})
	public ResponseEntity<AuthTokenResponse> register(
			@Valid @RequestBody RegisterRequest request,
			HttpServletRequest httpRequest
	) {
		AuthSessionResult result = authService.register(
				request,
				httpRequest.getHeader("User-Agent"),
				httpRequest.getRemoteAddr()
		);
		return ResponseEntity.status(HttpStatus.CREATED)
				.header(HttpHeaders.SET_COOKIE, cookieHelper.buildRefreshCookie(result.rawRefreshToken()).toString())
				.body(result.response());
	}

	@PostMapping("/login")
	@Operation(
			summary = "Iniciar sesión con correo o usuario",
			description = """
					**Finalidad:** autenticar un usuario existente desde la página `/login` (acepta correo electrónico o nombre de usuario).
					**Qué hace por dentro:** verifica la contraseña contra el hash `Argon2id` almacenado.
					- Si la cuenta **no tiene 2FA activo**: registra una nueva sesión (IP + User-Agent), devuelve `accessToken` JWT `RS256` + `user` y emite la cookie `HttpOnly` `pichanguinha_refresh`.
					- Si la cuenta **sí tiene 2FA activo**: devuelve `requiresTwoFactor: true` y un `challengeToken` temporal (5 min, bloqueado en `/api/v1/me/**`), **sin** emitir Access Token ni cookie hasta completar `POST /api/v1/auth/2fa/verify`.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Autenticación exitosa o desafío 2FA emitido (`requiresTwoFactor=true`)"),
			@ApiResponse(responseCode = "400", description = "Payload inválido"),
			@ApiResponse(responseCode = "401", description = "Credenciales inválidas o cuenta deshabilitada"),
			@ApiResponse(responseCode = "429", description = "Límite de peticiones excedido")
	})
	public ResponseEntity<AuthTokenResponse> login(
			@Valid @RequestBody LoginRequest request,
			HttpServletRequest httpRequest
	) {
		AuthSessionResult result = authService.login(
				request,
				httpRequest.getHeader("User-Agent"),
				httpRequest.getRemoteAddr()
		);
		if (result.rawRefreshToken() == null) {
			return ResponseEntity.ok(result.response());
		}
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, cookieHelper.buildRefreshCookie(result.rawRefreshToken()).toString())
				.body(result.response());
	}

	@PostMapping("/2fa/verify")
	@Operation(
			summary = "Completar inicio de sesión con código 2FA o código de respaldo",
			description = """
					**Finalidad:** segundo paso obligatorio del login cuando el usuario activó verificación en dos pasos (2FA).
					**Qué hace por dentro:** valida el `challengeToken` emitido por `/login` y verifica el código TOTP de 6 dígitos (RFC 6238, ventana ±30 s) contra el secreto cifrado con `AES-256-GCM`, o bien consume un código de respaldo `XXXX-XXXX` (hasheado con `Argon2id`, válido una sola vez).
					**Efecto:** si coincide, crea la sesión persistente, entrega Access JWT `RS256` y establece la cookie `HttpOnly`.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Verificación 2FA exitosa; sesión completa emitida"),
			@ApiResponse(responseCode = "400", description = "Payload inválido"),
			@ApiResponse(responseCode = "401", description = "Challenge token expirado/inválido o código incorrecto"),
			@ApiResponse(responseCode = "429", description = "Límite de peticiones excedido")
	})
	public ResponseEntity<AuthTokenResponse> verifyTwoFactor(
			@Valid @RequestBody TwoFactorVerifyRequest request,
			HttpServletRequest httpRequest
	) {
		AuthSessionResult result = authService.verifyTwoFactorLogin(
				request.challengeToken(),
				request.code(),
				httpRequest.getHeader("User-Agent"),
				httpRequest.getRemoteAddr()
		);
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, cookieHelper.buildRefreshCookie(result.rawRefreshToken()).toString())
				.body(result.response());
	}

	@PostMapping("/refresh")
	@SecurityRequirement(name = OpenApiConfig.REFRESH_COOKIE_SCHEME)
	@Operation(
			summary = "Rotar cookie de sesión y obtener un nuevo Access JWT",
			description = """
					**Finalidad:** mantener la sesión viva al recargar el navegador (`F5`) o cuando el `accessToken` de 15 min expira antes de llamar a endpoints protegidos (`/me/**` o `/me/favorites/**`).
					**Qué hace por dentro:** lee automáticamente la cookie `HttpOnly` `pichanguinha_refresh`, busca su hash `SHA-256`, rota el refresh token emitiendo uno nuevo dentro del mismo `family_id` y devuelve un nuevo `accessToken` RS256.
					**Seguridad anti-robo:** si se detecta la reutilización de un token ya rotado fuera de la ventana de gracia, revoca de inmediato toda la familia de sesiones obligando a reautenticar.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Sesión rotada y nuevo Access JWT emitido"),
			@ApiResponse(responseCode = "401", description = "Cookie ausente, expirada o revocada"),
			@ApiResponse(responseCode = "429", description = "Límite de peticiones excedido")
	})
	public ResponseEntity<AuthTokenResponse> refresh(HttpServletRequest httpRequest) {
		String rawRefreshToken = cookieHelper.extractRefreshToken(httpRequest);
		AuthSessionResult result = authService.refresh(
				rawRefreshToken,
				httpRequest.getHeader("User-Agent"),
				httpRequest.getRemoteAddr()
		);
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, cookieHelper.buildRefreshCookie(result.rawRefreshToken()).toString())
				.body(result.response());
	}

	@PostMapping("/logout")
	@Operation(
			summary = "Cerrar sesión del dispositivo actual",
			description = """
					**Finalidad:** cerrar sesión cuando el usuario hace clic en «Salir» en el navegador actual sin afectar otros dispositivos.
					**Qué hace por dentro:** revoca en base de datos la familia de refresh tokens asociada a la cookie actual y devuelve `Set-Cookie` con `Max-Age=0` para borrar `pichanguinha_refresh`.
					"""
	)
	@ApiResponse(responseCode = "204", description = "Sesión cerrada y cookie eliminada")
	public ResponseEntity<Void> logout(HttpServletRequest httpRequest) {
		String rawRefreshToken = cookieHelper.extractRefreshToken(httpRequest);
		authService.logout(rawRefreshToken);
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, cookieHelper.clearRefreshCookie().toString())
				.build();
	}

	@PostMapping("/logout-all")
	@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
	@Operation(
			summary = "Cerrar todas las sesiones activas de la cuenta",
			description = """
					**Finalidad:** botón de seguridad «Cerrar sesión en todos mis dispositivos» desde `/perfil`.
					**Qué hace por dentro:** marca como revocados todos los refresh tokens vigentes asociados al `userId` autenticado y limpia la cookie actual.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "204", description = "Todas las sesiones fueron revocadas"),
			@ApiResponse(responseCode = "401", description = "Bearer JWT ausente o inválido")
	})
	public ResponseEntity<Void> logoutAll(@AuthenticationPrincipal AuthPrincipal principal) {
		authService.logoutAll(principal.userId());
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, cookieHelper.clearRefreshCookie().toString())
				.build();
	}

	@PostMapping("/forgot-password")
	@Operation(
			summary = "Solicitar enlace de recuperación de contraseña",
			description = """
					**Finalidad:** primer paso cuando un usuario olvida su clave en `/forgot-password`.
					**Qué hace por dentro:** si existe una cuenta habilitada con ese correo, invalida enlaces previos, genera un token opaco aleatorio de un solo uso (válido 30 min, almacenado como hash `SHA-256`) y envía el enlace `${APP_FRONTEND_BASE_URL}/reset-password?token=...`.
					- En **Producción (`APP_MAIL_PROVIDER=resend`)**: envía correo real vía Resend desde `mail.pichanguinha.dev`.
					- En **Local (`APP_MAIL_PROVIDER=log`)**: imprime la URL completa con el token en la consola del backend (`[LOCAL EMAIL]`) para que puedas copiarla sin cuenta de correo.
					**Seguridad:** siempre responde `200` con el mismo mensaje genérico para impedir que un atacante descubra si un correo existe o no.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Solicitud procesada (respuesta genérica anti-enumeración)"),
			@ApiResponse(responseCode = "400", description = "Formato de correo inválido"),
			@ApiResponse(responseCode = "429", description = "Límite de peticiones excedido")
	})
	public MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
		passwordRecoveryService.requestPasswordReset(request.email());
		return new MessageResponse(
				"Si existe una cuenta asociada a ese correo, enviaremos las instrucciones para restablecer tu contraseña."
		);
	}

	@PostMapping("/reset-password")
	@Operation(
			summary = "Restablecer contraseña mediante token de recuperación",
			description = """
					**Finalidad:** segundo paso ejecutado desde `/reset-password?token=...`.
					**Qué hace por dentro:** valida fortaleza de la nueva contraseña, verifica el hash `SHA-256` del token (que exista, no haya expirado ni sido usado), marca el token como consumido, guarda el nuevo hash `Argon2id` y **revoca todas las sesiones activas** del usuario por seguridad.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Contraseña actualizada y sesiones previas revocadas"),
			@ApiResponse(responseCode = "400", description = "Token inválido/expirado/reutilizado o contraseña débil"),
			@ApiResponse(responseCode = "429", description = "Límite de peticiones excedido")
	})
	public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
		passwordRecoveryService.resetPassword(request.token(), request.newPassword());
		return new MessageResponse("Tu contraseña ha sido actualizada correctamente.");
	}
}
