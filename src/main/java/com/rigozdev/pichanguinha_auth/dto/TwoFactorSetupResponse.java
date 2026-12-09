package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Material generado para vincular una app autenticadora (Google Authenticator, 1Password, Authy) antes de activar el 2FA.")
public record TwoFactorSetupResponse(
		@Schema(description = "Secreto TOTP en formato Base32 (160 bits) para ingreso manual si no se escanea el QR.", example = "JBSWY3DPEHPK3PXP...")
		String secret,
		@Schema(description = "URI estándar `otpauth://totp/...` con la que el navegador dibuja localmente el código QR.", example = "otpauth://totp/Pichanguinha%20FC:hincha@pichanguinha.dev?secret=JBSWY3DPEHPK3PXP&issuer=Pichanguinha%20FC")
		String otpauthUri,
		@Schema(description = "Nombre del emisor mostrado dentro de la app autenticadora.", example = "Pichanguinha FC")
		String issuer,
		@Schema(description = "Cuenta o correo mostrado junto al emisor dentro de la app autenticadora.", example = "hincha@pichanguinha.dev")
		String accountName
) {}
