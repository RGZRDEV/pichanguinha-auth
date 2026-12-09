package com.rigozdev.pichanguinha_auth.dto;

import com.rigozdev.pichanguinha_auth.entity.UserAccount;
import com.rigozdev.pichanguinha_auth.entity.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "Vista administrativa de una cuenta de usuario mostrada en el panel `/admin/usuarios`.")
public record AdminUserResponse(
		@Schema(description = "Identificador UUID del usuario.", example = "550e8400-e29b-41d4-a716-446655440000")
		UUID id,
		@Schema(description = "Correo electrónico registrado.", example = "hincha@pichanguinha.dev")
		String email,
		@Schema(description = "Nombre de usuario único.", example = "hincha_oro")
		String username,
		@Schema(description = "Nombre visible del usuario.", example = "Hincha de Oro")
		String displayName,
		@Schema(description = "Rol asignado (`USER` o `ADMIN`).", example = "USER")
		UserRole role,
		@Schema(description = "Indica si la cuenta está activa (`true`) o suspendida (`false`).", example = "true")
		boolean enabled,
		@Schema(description = "Indica si el usuario tiene activada la verificación en dos pasos (2FA TOTP).", example = "false")
		boolean totpEnabled,
		@Schema(description = "Fecha y hora UTC de registro de la cuenta.", example = "2026-12-01T15:30:00Z")
		Instant createdAt,
		@Schema(description = "Fecha y hora UTC del último inicio de sesión.", example = "2026-12-08T20:10:00Z", nullable = true)
		Instant lastLoginAt
) {
	public static AdminUserResponse from(UserAccount user) {
		return new AdminUserResponse(
				user.getId(),
				user.getEmail(),
				user.getUsername(),
				user.getDisplayName(),
				user.getRole(),
				user.isEnabled(),
				user.isTotpEnabled(),
				user.getCreatedAt(),
				user.getLastLoginAt()
		);
	}
}
