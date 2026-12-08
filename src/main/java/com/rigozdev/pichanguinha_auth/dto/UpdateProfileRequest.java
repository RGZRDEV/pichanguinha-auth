package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Actualización de datos editables del perfil de usuario")
public record UpdateProfileRequest(
		@Schema(description = "Nombre visible (2-80 caracteres)", example = "Rodrigo Hincha")
		@NotBlank @Size(min = 2, max = 80) String displayName,

		@Schema(description = "Biografía corta opcional (máx. 240 caracteres)", example = "Siguiendo la Liga Chilena y la Libertadores.")
		@Size(max = 240) String bio,

		@Schema(description = "Código de competición favorita (ej. CHI, PL, CLI) o vacío", example = "CHI")
		@Pattern(regexp = "^[A-Za-z0-9]{0,16}$", message = "preferredCompetitionCode must be alphanumeric up to 16 chars") String preferredCompetitionCode
) {}
