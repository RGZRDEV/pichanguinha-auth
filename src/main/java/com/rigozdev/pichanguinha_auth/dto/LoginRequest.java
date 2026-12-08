package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Credenciales de inicio de sesión")
public record LoginRequest(
		@Schema(description = "Correo electrónico o nombre de usuario", example = "hincha@pichanguinha.dev")
		@NotBlank @Size(max = 160) String identifier,

		@Schema(description = "Contraseña de la cuenta", example = "CopaLibertadores2026!")
		@NotBlank @Size(max = 128) String password
) {}
