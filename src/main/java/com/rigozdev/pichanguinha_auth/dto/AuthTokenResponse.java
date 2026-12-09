package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(
		description = """
				Resultado de autenticación o renovación de sesión.
				Tiene dos modos posibles:
				1) **Sesión completa (`requiresTwoFactor = false`)**: incluye `accessToken` JWT (válido por 15 min) y `user`, además de emitir la cookie `HttpOnly` `pichanguinha_refresh`.
				2) **Desafío 2FA pendiente (`requiresTwoFactor = true`)**: ocurre en `/login` cuando el usuario tiene 2FA activo; `accessToken` y `user` son `null` y se devuelve `challengeToken` (válido por 5 min) para completar el acceso en `POST /api/v1/auth/2fa/verify`.
				"""
)
public record AuthTokenResponse(
		@Schema(
				description = "Token JWT RS256 de acceso (15 min) para enviar en el header `Authorization: Bearer <token>`. Es `null` mientras el desafío 2FA esté pendiente.",
				example = "eyJhbGciOiJSUzI1NiIsImtpZCI6InBpY2hhbmd1aW5oYS1hdXRoLWRldi0xIn0...",
				nullable = true
		)
		String accessToken,
		@Schema(
				description = "Perfil resumido de la cuenta autenticada. Es `null` si `requiresTwoFactor` es `true`.",
				nullable = true
		)
		UserProfileResponse user,
		@Schema(
				description = "Indica si la cuenta tiene 2FA activo y falta verificar el código TOTP o de respaldo antes de emitir la sesión definitiva.",
				example = "false"
		)
		boolean requiresTwoFactor,
		@Schema(
				description = "JWT temporal (5 min, `purpose=2fa_challenge`) que debe enviarse a `POST /api/v1/auth/2fa/verify`. Es `null` cuando la sesión ya está completa.",
				example = "null",
				nullable = true
		)
		String challengeToken
) {
	public static AuthTokenResponse authenticated(String accessToken, UserProfileResponse user) {
		return new AuthTokenResponse(accessToken, user, false, null);
	}

	public static AuthTokenResponse twoFactorRequired(String challengeToken) {
		return new AuthTokenResponse(null, null, true, challengeToken);
	}
}
