package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Respuesta informativa simple con un mensaje legible para la interfaz de usuario.")
public record MessageResponse(
		@Schema(description = "Texto descriptivo del resultado de la operación.", example = "Tu contraseña ha sido actualizada correctamente.")
		String message
) {}
