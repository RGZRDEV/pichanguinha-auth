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
		@Pattern(regexp = "^[A-Za-z0-9]{0,16}$", message = "preferredCompetitionCode must be alphanumeric up to 16 chars") String preferredCompetitionCode,

		@Schema(description = "Formato horario preferido (`12h` o `24h`). Si es nulo, mantiene el actual.", example = "12h", allowableValues = {"12h", "24h"}, nullable = true)
		@Pattern(regexp = "^(12h|24h)$", message = "timeFormat must be '12h' or '24h'") String timeFormat,

		@Schema(description = "Tema visual preferido (`dark` o `light`). Si es nulo, mantiene el actual.", example = "light", allowableValues = {"dark", "light"}, nullable = true)
		@Pattern(regexp = "^(dark|light)$", message = "preferredTheme must be 'dark' or 'light'") String preferredTheme
) {
	public UpdateProfileRequest(String displayName, String bio, String preferredCompetitionCode) {
		this(displayName, bio, preferredCompetitionCode, null, null);
	}
}
