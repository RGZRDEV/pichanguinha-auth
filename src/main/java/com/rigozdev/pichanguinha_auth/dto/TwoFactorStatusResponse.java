package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Estado actual de la verificación en dos pasos (2FA TOTP) del usuario autenticado.")
public record TwoFactorStatusResponse(
		@Schema(description = "Verdadero si el usuario ya completó y activó la protección TOTP.", example = "true")
		boolean totpEnabled,
		@Schema(description = "Cantidad de códigos de respaldo `XXXX-XXXX` aún disponibles sin usar (máximo 8 al activar/regenerar).", example = "8")
		long remainingRecoveryCodes
) {}
