package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Confirmación sensible de seguridad para desactivar 2FA o regenerar códigos de respaldo")
public record TwoFactorActionRequest(
		@Schema(description = "Contraseña actual de la cuenta", example = "CopaLibertadores2026!")
		@NotBlank(message = "Ingresa tu contraseña actual para confirmar esta operación.")
		@Size(max = 128)
		String currentPassword,

		@Schema(description = "Código TOTP vigente o código de respaldo no utilizado", example = "ABCD-EF23")
		@NotBlank(message = "Ingresa tu código TOTP actual o un código de respaldo.")
		@Size(max = 32)
		String code
) {}
