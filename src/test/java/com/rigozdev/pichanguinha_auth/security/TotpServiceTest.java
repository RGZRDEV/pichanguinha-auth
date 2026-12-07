package com.rigozdev.pichanguinha_auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rigozdev.pichanguinha_auth.config.AppProperties;
import com.rigozdev.pichanguinha_auth.config.AppProperties.AuthProperties;
import com.rigozdev.pichanguinha_auth.config.AppProperties.CookieProperties;
import com.rigozdev.pichanguinha_auth.config.AppProperties.JwtProperties;
import com.rigozdev.pichanguinha_auth.config.AppProperties.MailProperties;
import com.rigozdev.pichanguinha_auth.config.AppProperties.SecurityProperties;
import com.rigozdev.pichanguinha_auth.config.AppProperties.TotpProperties;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

class TotpServiceTest {

	private static TotpService createService(String base64Key) {
		var props = new AppProperties(
				new AuthProperties(
						new JwtProperties("kid", "pichanguinha-auth", "pichanguinha-fc", null, null, 15, 30, 0),
						new CookieProperties(false, "Lax", "/api/v1/auth"),
						new TotpProperties(base64Key, "Pichanguinha FC"),
						false,
						null,
						"http://localhost:5173"
				),
				new SecurityProperties(List.of("http://localhost:5173"), 1000, 1000),
				new MailProperties("log", "", "no-reply@test.local")
		);
		return new TotpService(props);
	}

	@Test
	void generatesAndVerifiesTotpCodesWithinClockSkewAndEncryptsSecret() {
		byte[] key = new byte[32];
		new SecureRandom().nextBytes(key);
		TotpService service = createService(Base64.getEncoder().encodeToString(key));

		String secret = service.generateBase32Secret();
		assertThat(secret).matches("^[A-Z2-7]{32}$");

		String encrypted = service.encryptSecret(secret);
		assertThat(encrypted).startsWith("v1:").isNotEqualTo(secret);
		assertThat(service.decryptSecret(encrypted)).isEqualTo(secret);

		String uri = service.buildOtpAuthUri("hincha@pichanguinha.cl", secret);
		assertThat(uri)
				.startsWith("otpauth://totp/Pichanguinha%20FC:hincha%40pichanguinha.cl?")
				.contains("secret=" + secret)
				.contains("digits=6")
				.contains("period=30");

		Instant now = Instant.parse("2026-12-06T22:00:00Z");
		String codeNow = service.generateCode(secret, now);
		assertThat(codeNow).matches("^\\d{6}$");
		assertThat(service.verifyCode(secret, codeNow, now)).isTrue();
		assertThat(service.verifyCode(secret, codeNow, now.plusSeconds(30))).isTrue();
		assertThat(service.verifyCode(secret, codeNow, now.plusSeconds(90))).isFalse();
		assertThat(service.verifyCode(secret, "abcdef", now)).isFalse();
	}

	@Test
	void generatesReadableRecoveryCodesAndRejectsInvalidAesKeyLength() {
		TotpService service = createService("");
		List<String> codes = service.generateRecoveryCodes(8);
		assertThat(codes).hasSize(8);
		assertThat(codes).allSatisfy(code -> assertThat(code).matches("^[A-HJ-NP-Z2-9]{4}-[A-HJ-NP-Z2-9]{4}$"));
		assertThat(TotpService.normalizeRecoveryCode(" abcd-efgh ")).isEqualTo("ABCDEFGH");

		String invalidKey = Base64.getEncoder().encodeToString(new byte[16]);
		assertThatThrownBy(() -> createService(invalidKey))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("32 bytes");
	}
}
