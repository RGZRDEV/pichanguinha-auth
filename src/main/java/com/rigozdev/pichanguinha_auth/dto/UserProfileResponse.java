package com.rigozdev.pichanguinha_auth.dto;

import com.rigozdev.pichanguinha_auth.entity.UserAccount;
import com.rigozdev.pichanguinha_auth.entity.UserRole;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "Datos públicos del perfil del usuario autenticado (nunca incluye hashes de contraseña ni secretos TOTP).")
public record UserProfileResponse(
		@Schema(description = "Identificador único UUID del usuario (claim `sub` del JWT).", example = "550e8400-e29b-41d4-a716-446655440000")
		UUID id,
		@Schema(description = "Correo electrónico registrado de la cuenta.", example = "hincha@pichanguinha.dev")
		String email,
		@Schema(description = "Nombre de usuario único usado para iniciar sesión y mostrarse en la interfaz.", example = "hincha_oro")
		String username,
		@Schema(description = "Nombre visible del usuario en perfil y barra superior.", example = "Hincha de Oro")
		String displayName,
		@Schema(description = "Rol de autorización asignado (`USER` o `ADMIN`).", example = "USER")
		UserRole role,
		@Schema(description = "Código de liga favorita configurada por defecto (ej. `CHI`, `PL`, `CL`).", example = "CHI", nullable = true)
		String preferredCompetitionCode,
		@Schema(description = "Biografía breve opcional (máximo 240 caracteres).", example = "Seguimos la Copa Libertadores y la Premier League.", nullable = true)
		String bio,
		@Schema(description = "Formato horario preferido para fechas y horarios (`24h` o `12h`).", example = "24h")
		String timeFormat,
		@Schema(description = "Tema visual guardado por el usuario (`dark` o `light`), o nulo si usa preferencia del navegador.", example = "light", nullable = true)
		String preferredTheme,
		@Schema(description = "Indica si la verificación en dos pasos (2FA TOTP) está activa en esta cuenta.", example = "true")
		boolean totpEnabled,
		@Schema(description = "Fecha y hora UTC de creación de la cuenta.", example = "2026-12-01T15:30:00Z")
		Instant createdAt,
		@Schema(description = "Fecha y hora UTC del último inicio de sesión exitoso.", example = "2026-12-08T20:10:00Z", nullable = true)
		Instant lastLoginAt
) {
	public static UserProfileResponse from(UserAccount user) {
		return new UserProfileResponse(
				user.getId(),
				user.getEmail(),
				user.getUsername(),
				user.getDisplayName(),
				user.getRole(),
				user.getPreferredCompetitionCode(),
				user.getBio(),
				user.getTimeFormat() != null ? user.getTimeFormat() : "24h",
				user.getPreferredTheme(),
				user.isTotpEnabled(),
				user.getCreatedAt(),
				user.getLastLoginAt()
		);
	}
}
