package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;

@Schema(description = "Actualización rápida de preferencias de visualización de la cuenta autenticada (cualquier campo nulo se mantiene sin cambios).")
public record UpdatePreferencesRequest(
		@Schema(description = "Formato horario preferido para fechas y horas de partidos.", example = "12h", allowableValues = {"12h", "24h"}, nullable = true)
		@Pattern(regexp = "^(12h|24h)$", message = "timeFormat must be '12h' or '24h'")
		String timeFormat,

		@Schema(description = "Tema visual preferido en la aplicación web.", example = "light", allowableValues = {"dark", "light"}, nullable = true)
		@Pattern(regexp = "^(dark|light)$", message = "preferredTheme must be 'dark' or 'light'")
		String preferredTheme,

		@Schema(description = "Código de competición favorita (ej. CHI, PL, CLI) o cadena vacía para limpiar.", example = "CHI", nullable = true)
		@Pattern(regexp = "^[A-Za-z0-9]{0,16}$", message = "preferredCompetitionCode must be alphanumeric up to 16 chars")
		String preferredCompetitionCode
) {}
