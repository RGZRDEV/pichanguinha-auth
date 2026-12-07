package com.rigozdev.pichanguinha_auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
		@NotBlank @Email @Size(max = 160) String email,
		@NotBlank @Pattern(regexp = "^[a-zA-Z0-9._-]{3,40}$", message = "username must be 3-40 characters (letters, digits, ., _, -)") String username,
		@NotBlank @Size(min = 2, max = 80) String displayName,
		@NotBlank @Size(min = 10, max = 128) String password
) {}
