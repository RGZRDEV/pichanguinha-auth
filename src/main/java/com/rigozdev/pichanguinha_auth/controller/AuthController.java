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
			description = "Valida política de contraseña fuerte (10+ caracteres, mayúscula, minúscula y número/símbolo), hashea con **Argon2id**, asigna rol `USER` (o `ADMIN` si coincide con `APP_BOOTSTRAP_ADMIN_EMAIL`), entrega Access JWT `RS256` en el cuerpo y establece la cookie `HttpOnly` `pichanguinha_refresh`."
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
			description = "Autentica credenciales mediante **Argon2id**. Si la cuenta **no** tiene 2FA activo, entrega Access JWT `RS256` + cookie `HttpOnly` `pichanguinha_refresh`. Si **sí** tiene 2FA activo, responde `requiresTwoFactor: true` con un `challengeToken` de 5 min (sin cookie ni Access Token hasta validar en `/2fa/verify`)."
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
			description = "Valida el `challengeToken` emitido por `/login` junto a un código TOTP de 6 dígitos (RFC 6238, ventana ±30 s) o un código de respaldo `XXXX-XXXX` (de un solo uso). Si es válido, emite Access JWT `RS256` y cookie `HttpOnly`."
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
			description = "Lee la cookie `HttpOnly` `pichanguinha_refresh`, rota el token emitiendo uno nuevo dentro del mismo `family_id` y retorna un nuevo Access JWT `RS256`. Si detecta reuso fuera de la ventana de gracia, revoca automáticamente toda la familia de sesiones."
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
			description = "Revoca la familia del refresh token asociado a la cookie actual y limpia la cookie `pichanguinha_refresh` (`Max-Age=0`)."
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
			description = "Revoca todos los refresh tokens activos de la cuenta en todos los dispositivos y limpia la cookie actual."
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
			description = "Si existe una cuenta habilitada con ese correo, invalida enlaces previos, genera un token opaco de un solo uso (30 min, almacenado como `SHA-256`) y lo envía por correo (`Resend` en producción o log en desarrollo). Siempre responde `200` con el mismo mensaje para evitar enumeración de correos."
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
			description = "Valida fortaleza de la nueva contraseña, verifica que el token no esté expirado ni utilizado, lo marca como usado, guarda el nuevo hash `Argon2id` y **revoca todas las sesiones activas** del usuario."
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
