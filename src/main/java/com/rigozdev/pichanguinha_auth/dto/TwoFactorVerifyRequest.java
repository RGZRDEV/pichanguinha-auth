package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Confirmación de segundo factor durante el inicio de sesión")
public record TwoFactorVerifyRequest(
		@Schema(description = "Token temporal JWT RS256 emitido por /api/v1/auth/login cuando requiresTwoFactor=true")
		@NotBlank(message = "El token temporal de verificación es obligatorio.")
		String challengeToken,

		@Schema(description = "Código TOTP de 6 dígitos o código de respaldo XXXX-XXXX", example = "123456")
		@NotBlank(message = "El código de verificación es obligatorio.")
		@Size(max = 32)
		String code
) {}
