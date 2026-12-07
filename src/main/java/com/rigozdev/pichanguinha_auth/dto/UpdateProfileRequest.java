package com.rigozdev.pichanguinha_auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
		@NotBlank @Size(min = 2, max = 80) String displayName,
		@Size(max = 240) String bio,
		@Pattern(regexp = "^[A-Za-z0-9]{0,16}$", message = "preferredCompetitionCode must be alphanumeric up to 16 chars") String preferredCompetitionCode
) {}
