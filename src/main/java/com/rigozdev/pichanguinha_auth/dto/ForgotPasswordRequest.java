package com.rigozdev.pichanguinha_auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForgotPasswordRequest(
		@NotBlank(message = "El correo electrónico es obligatorio.")
		@Email(message = "Ingresa un correo electrónico válido.")
		@Size(max = 160)
		String email
) {}
