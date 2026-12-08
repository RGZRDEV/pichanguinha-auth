package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Activación o suspensión administrativa de cuenta")
public record UpdateStatusRequest(
		@Schema(description = "true para habilitar la cuenta, false para suspenderla", example = "true")
		@NotNull Boolean enabled
) {}
