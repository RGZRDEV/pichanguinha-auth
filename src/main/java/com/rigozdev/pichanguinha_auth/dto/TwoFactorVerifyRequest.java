package com.rigozdev.pichanguinha_auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TwoFactorVerifyRequest(
		@NotBlank(message = "El token temporal de verificación es obligatorio.")
		String challengeToken,

		@NotBlank(message = "El código de verificación es obligatorio.")
		@Size(max = 32)
		String code
) {}
