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
			description = "Indica si TOTP está habilitado y cuántos códigos de respaldo permanecen sin usar."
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
			description = "Genera un secreto Base32 de 160 bits, lo guarda cifrado con `AES-256-GCM` como pendiente (sin activar 2FA aún) y retorna el secreto y la URI `otpauth://` para renderizar el QR localmente en el navegador."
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
			description = "Verifica el código TOTP ingresado contra el secreto pendiente, activa 2FA en la cuenta y genera 8 códigos de respaldo legibles (`XXXX-XXXX`, mostrados una sola vez y almacenados como hashes `Argon2id`)."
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
			description = "Exige contraseña actual y código TOTP (o de respaldo). Borra el secreto cifrado y todos los códigos de respaldo."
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
			description = "Requiere contraseña actual y código TOTP (o respaldo vigente). Invalida inmediatamente los códigos anteriores y devuelve 8 nuevos códigos."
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
