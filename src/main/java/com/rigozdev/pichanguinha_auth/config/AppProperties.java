package com.rigozdev.pichanguinha_auth.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
		AuthProperties auth,
		SecurityProperties security,
		MailProperties mail
) {
	public record AuthProperties(
			JwtProperties jwt,
			CookieProperties cookie,
			TotpProperties totp,
			boolean requireStaticKeys,
			String bootstrapAdminEmail,
			String frontendBaseUrl
	) {}

	public record JwtProperties(
			String keyId,
			String issuer,
			String audience,
			String privateKeyPem,
			String publicKeyPem,
			long accessTtlMinutes,
			long refreshTtlDays,
			long refreshGraceSeconds
	) {}

	public record CookieProperties(
			boolean secure,
			String sameSite,
			String path
	) {}

	public record TotpProperties(
			String encryptionKey,
			String issuer
	) {}

	public record SecurityProperties(
			List<String> corsAllowedOrigins,
			int authRateLimitPerMinute,
			int generalRateLimitPerMinute
	) {}

	public record MailProperties(
			String provider,
			String resendApiKey,
			String from
	) {}
}
