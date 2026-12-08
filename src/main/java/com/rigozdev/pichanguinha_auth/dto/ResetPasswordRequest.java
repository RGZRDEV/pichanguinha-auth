package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Confirmación de restablecimiento de contraseña mediante token de un solo uso")
public record ResetPasswordRequest(
		@Schema(description = "Token opaco recibido por query string en el enlace del correo")
		@NotBlank(message = "El token de recuperación es obligatorio.")
		@Size(max = 200)
		String token,

		@Schema(description = "Nueva contraseña fuerte (10-128 caracteres, mayúscula, minúscula y número o símbolo)", example = "NuevaClaveSegura2026!")
		@NotBlank(message = "La nueva contraseña es obligatoria.")
		@Size(min = 10, max = 128, message = "La contraseña debe tener entre 10 y 128 caracteres.")
		String newPassword
) {}
