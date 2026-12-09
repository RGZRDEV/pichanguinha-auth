package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Nuevo lote de 8 códigos de respaldo de un solo uso tras invalidar los anteriores.")
public record RecoveryCodesResponse(
		@Schema(description = "8 nuevos códigos de emergencia (`XXXX-XXXX`). Guárdalos en un lugar seguro; no pueden volver a consultarse después.", example = "[\"K9L8-M7N6\", \"P5Q4-R3S2\"]")
		List<String> recoveryCodes
) {}
