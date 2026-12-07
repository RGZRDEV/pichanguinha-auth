package com.rigozdev.pichanguinha_auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
		@NotBlank(message = "El token de recuperación es obligatorio.")
		@Size(max = 200)
		String token,

		@NotBlank(message = "La nueva contraseña es obligatoria.")
		@Size(min = 10, max = 128, message = "La contraseña debe tener entre 10 y 128 caracteres.")
		String newPassword
) {}
