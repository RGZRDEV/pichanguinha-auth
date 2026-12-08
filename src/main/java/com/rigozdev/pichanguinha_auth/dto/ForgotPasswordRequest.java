package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Solicitud de enlace temporal para restablecer contraseña")
public record ForgotPasswordRequest(
		@Schema(description = "Correo electrónico registrado", example = "hincha@pichanguinha.dev")
		@NotBlank(message = "El correo electrónico es obligatorio.")
		@Email(message = "Ingresa un correo electrónico válido.")
		@Size(max = 160)
		String email
) {}
