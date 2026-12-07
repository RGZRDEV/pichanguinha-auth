package com.rigozdev.pichanguinha_auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TwoFactorCodeRequest(
		@NotBlank(message = "El código de 6 dígitos es obligatorio.")
		@Size(max = 32)
		String code
) {}
