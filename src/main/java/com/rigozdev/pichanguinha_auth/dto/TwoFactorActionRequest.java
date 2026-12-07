package com.rigozdev.pichanguinha_auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TwoFactorActionRequest(
		@NotBlank(message = "Ingresa tu contraseña actual para confirmar esta operación.")
		@Size(max = 128)
		String currentPassword,

		@NotBlank(message = "Ingresa tu código TOTP actual o un código de respaldo.")
		@Size(max = 32)
		String code
) {}
