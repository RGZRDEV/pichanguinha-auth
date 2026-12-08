package com.rigozdev.pichanguinha_auth.dto;

import com.rigozdev.pichanguinha_auth.entity.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Cambio administrativo de rol de usuario")
public record UpdateRoleRequest(
		@Schema(description = "Nuevo rol a asignar", example = "ADMIN")
		@NotNull UserRole role
) {}
