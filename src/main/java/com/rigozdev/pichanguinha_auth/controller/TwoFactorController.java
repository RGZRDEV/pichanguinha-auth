package com.rigozdev.pichanguinha_auth.controller;

import com.rigozdev.pichanguinha_auth.config.OpenApiConfig;
import com.rigozdev.pichanguinha_auth.dto.RecoveryCodesResponse;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorActionRequest;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorCodeRequest;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorEnableResponse;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorSetupResponse;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorStatusResponse;
import com.rigozdev.pichanguinha_auth.security.AuthPrincipal;
import com.rigozdev.pichanguinha_auth.service.TwoFactorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/2fa")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
@Tag(
		name = "Two-Factor Authentication (2FA)",
		description = "Configuración TOTP RFC 6238 (secretos cifrados en reposo con AES-256-GCM) y gestión de 8 códigos de respaldo Argon2id"
)
public class TwoFactorController {

	private final TwoFactorService twoFactorService;

	public TwoFactorController(TwoFactorService twoFactorService) {
		this.twoFactorService = twoFactorService;
	}

	@GetMapping("/status")
	@Operation(
			summary = "Consultar estado de 2FA de la cuenta",
			description = """
					**Finalidad:** consultar desde `/perfil` si la cuenta tiene activada la verificación en dos pasos y cuántos códigos de respaldo `XXXX-XXXX` quedan sin usar.
					**Cuándo se llama:** al abrir la pestaña o sección de seguridad de `/perfil`.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Estado de 2FA obtenido"),
			@ApiResponse(responseCode = "401", description = "Bearer JWT ausente o inválido")
	})
	public TwoFactorStatusResponse status(@AuthenticationPrincipal AuthPrincipal principal) {
		return twoFactorService.getStatus(principal.userId());
	}

	@PostMapping("/setup")
	@Operation(
			summary = "Iniciar enrolamiento 2FA TOTP",
			description = """
					**Finalidad:** generar el secreto inicial para mostrar el código QR en `/perfil` antes de confirmar el 2FA.
					**Qué hace por dentro:** genera un secreto Base32 aleatorio de 160 bits, lo cifra con `AES-256-GCM` usando `APP_TOTP_ENCRYPTION_KEY` y lo guarda como pendiente (el 2FA **no** bloquea el login hasta completar `/enable`).
					**Privacidad:** devuelve el secreto y la URI `otpauth://` para que el propio navegador dibuje el QR localmente sin enviar secretos a servicios externos.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Secreto y URI `otpauth://` generados"),
			@ApiResponse(responseCode = "400", description = "2FA ya se encuentra habilitado"),
			@ApiResponse(responseCode = "401", description = "Bearer JWT ausente o inválido")
	})
	public TwoFactorSetupResponse setup(@AuthenticationPrincipal AuthPrincipal principal) {
		return twoFactorService.initiateSetup(principal.userId());
	}

	@PostMapping("/enable")
	@Operation(
			summary = "Confirmar y activar 2FA con un código de 6 dígitos",
			description = """
					**Finalidad:** confirmar que la app autenticadora quedó bien vinculada al secreto pendiente y activar 2FA definitivamente.
					**Qué hace por dentro:** valida el código TOTP de 6 dígitos (RFC 6238), activa `totpEnabled = true` y genera 8 códigos de respaldo legibles (`XXXX-XXXX`) que se muestran una única vez al usuario mientras en DB se guardan hasheados con `Argon2id`.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "2FA activado y 8 códigos de respaldo emitidos"),
			@ApiResponse(responseCode = "400", description = "Código TOTP inválido o setup no iniciado"),
			@ApiResponse(responseCode = "401", description = "Bearer JWT ausente o inválido")
	})
	public TwoFactorEnableResponse enable(
			@AuthenticationPrincipal AuthPrincipal principal,
			@Valid @RequestBody TwoFactorCodeRequest request
	) {
		return twoFactorService.enableTwoFactor(principal.userId(), request.code());
	}

	@PostMapping("/disable")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(
			summary = "Desactivar 2FA en la cuenta",
			description = """
					**Finalidad:** deshabilitar la protección en dos pasos desde `/perfil`.
					**Seguridad:** exige contraseña actual válida y un código TOTP (o código de respaldo) para evitar desactivaciones no autorizadas si alguien dejó la sesión abierta. Borra el secreto cifrado y todos los códigos de respaldo.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "204", description = "2FA desactivado correctamente"),
			@ApiResponse(responseCode = "400", description = "2FA no estaba activo o payload inválido"),
			@ApiResponse(responseCode = "401", description = "JWT inválido, contraseña incorrecta o código 2FA inválido")
	})
	public void disable(
			@AuthenticationPrincipal AuthPrincipal principal,
			@Valid @RequestBody TwoFactorActionRequest request
	) {
		twoFactorService.disableTwoFactor(principal.userId(), request);
	}

	@PostMapping("/recovery-codes/regenerate")
	@Operation(
			summary = "Regenerar 8 nuevos códigos de respaldo",
			description = """
					**Finalidad:** emitir 8 códigos de respaldo nuevos si el usuario agotó o extravió los anteriores.
					**Qué hace por dentro:** verifica contraseña actual + código TOTP (o respaldo vigente), invalida todos los códigos previos y devuelve los 8 nuevos códigos en texto plano una sola vez.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "8 nuevos códigos generados"),
			@ApiResponse(responseCode = "400", description = "2FA no está activo o payload inválido"),
			@ApiResponse(responseCode = "401", description = "Contraseña actual o código 2FA inválido")
	})
	public RecoveryCodesResponse regenerateRecoveryCodes(
			@AuthenticationPrincipal AuthPrincipal principal,
			@Valid @RequestBody TwoFactorActionRequest request
	) {
		return twoFactorService.regenerateRecoveryCodes(principal.userId(), request);
	}
}
