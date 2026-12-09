package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Confirmación de activación del 2FA junto a los 8 códigos de respaldo de emergencia (mostrados una sola vez).")
public record TwoFactorEnableResponse(
		@Schema(description = "Confirma que la verificación en dos pasos quedó activa.", example = "true")
		boolean totpEnabled,
		@Schema(description = "Lista de 8 códigos de respaldo de un solo uso (`XXXX-XXXX`). Se muestran en texto plano una única vez; la base de datos solo almacena sus hashes Argon2id.", example = "[\"A1B2-C3D4\", \"E5F6-G7H8\"]")
		List<String> recoveryCodes
) {}
