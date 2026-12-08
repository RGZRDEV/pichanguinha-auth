package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Datos para registrar una nueva cuenta de usuario")
public record RegisterRequest(
		@Schema(description = "Correo electrónico único (se normaliza a minúsculas)", example = "hincha@pichanguinha.dev")
		@NotBlank @Email @Size(max = 160) String email,

		@Schema(description = "Nombre de usuario único (3-40 caracteres: letras, dígitos, ., _, -)", example = "hincha_fc")
		@NotBlank @Pattern(regexp = "^[a-zA-Z0-9._-]{3,40}$", message = "username must be 3-40 characters (letters, digits, ., _, -)") String username,

		@Schema(description = "Nombre público mostrado en la aplicación", example = "Hincha FC")
		@NotBlank @Size(min = 2, max = 80) String displayName,

		@Schema(description = "Contraseña fuerte (10-128 caracteres, con mayúscula, minúscula y número o símbolo)", example = "CopaLibertadores2026!")
		@NotBlank @Size(min = 10, max = 128) String password
) {}
