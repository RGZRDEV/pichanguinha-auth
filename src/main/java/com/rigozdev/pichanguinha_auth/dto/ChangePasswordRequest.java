package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Cambio de contraseña desde sesión autenticada")
public record ChangePasswordRequest(
		@Schema(description = "Contraseña actual de la cuenta", example = "CopaLibertadores2026!")
		@NotBlank @Size(max = 128) String currentPassword,

		@Schema(description = "Nueva contraseña fuerte (10-128 caracteres)", example = "CampeonChile2026#")
		@NotBlank @Size(min = 10, max = 128) String newPassword
) {}
