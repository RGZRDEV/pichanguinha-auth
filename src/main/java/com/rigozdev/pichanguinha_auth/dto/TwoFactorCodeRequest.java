package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Código TOTP de 6 dígitos para confirmar la activación 2FA")
public record TwoFactorCodeRequest(
		@Schema(description = "Código TOTP de 6 dígitos de la app autenticadora", example = "482910")
		@NotBlank(message = "El código de 6 dígitos es obligatorio.")
		@Size(max = 32)
		String code
) {}
