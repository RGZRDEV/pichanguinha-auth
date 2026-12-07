package com.rigozdev.pichanguinha_auth.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.SignedJWT;
import com.rigozdev.pichanguinha_auth.config.AppProperties;
import com.rigozdev.pichanguinha_auth.config.AppProperties.AuthProperties;
import com.rigozdev.pichanguinha_auth.config.AppProperties.CookieProperties;
import com.rigozdev.pichanguinha_auth.config.AppProperties.JwtProperties;
import com.rigozdev.pichanguinha_auth.config.AppProperties.MailProperties;
import com.rigozdev.pichanguinha_auth.config.AppProperties.SecurityProperties;
import com.rigozdev.pichanguinha_auth.config.AppProperties.TotpProperties;
import com.rigozdev.pichanguinha_auth.entity.UserAccount;
import com.rigozdev.pichanguinha_auth.entity.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class RsaJwtServiceTest {

	private static final Instant T0 = Instant.parse("2026-12-06T20:00:00Z");

	private static AppProperties testProperties() {
		return new AppProperties(
				new AuthProperties(
						new JwtProperties("test-kid-1", "pichanguinha-auth", "pichanguinha-fc", null, null, 15, 30, 0),
						new CookieProperties(false, "Lax", "/api/v1/auth"),
						new TotpProperties(null, "Pichanguinha FC"),
						false,
						null,
						"http://localhost:5173"
				),
				new SecurityProperties(List.of("http://localhost:5173"), 1000, 1000),
				new MailProperties("log", "", "no-reply@test.local")
		);
	}

	@Test
	void issuesRs256TokenVerifiableViaJwksPublicKeyAndRejectsTamperingOrExpiry() throws Exception {
		AppProperties props = testProperties();
		RsaKeyProvider keyProvider = new RsaKeyProvider(props);
		AtomicReference<Instant> clockRef = new AtomicReference<>(T0);
		Clock mutableClock = new Clock() {
			@Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
			@Override public Clock withZone(java.time.ZoneId zone) { return this; }
			@Override public Instant instant() { return clockRef.get(); }
		};

		RsaJwtService service = new RsaJwtService(keyProvider, props, mutableClock);
		UUID userId = UUID.randomUUID();
		UserAccount user = new UserAccount(
				userId, "hincha@pichanguinha.cl", "hincha_fc", "Hincha FC",
				"$argon2id$hash", UserRole.USER, T0
		);

		String token = service.issueAccessToken(user);
		SignedJWT parsed = SignedJWT.parse(token);

		assertThat(parsed.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.RS256);
		assertThat(parsed.getHeader().getKeyID()).isEqualTo("test-kid-1");

		// External Resource Server (like pichanguinha-fc) verifies signature using ONLY public JWKS
		RSAKey publicFromJwks = (RSAKey) keyProvider.publicJwkSet().getKeyByKeyId("test-kid-1");
		assertThat(publicFromJwks).isNotNull();
		assertThat(publicFromJwks.isPrivate()).isFalse();
		assertThat(parsed.verify(new RSASSAVerifier(publicFromJwks.toRSAPublicKey()))).isTrue();

		var principal = service.verifyAccessToken(token);
		assertThat(principal).isPresent();
		assertThat(principal.get().userId()).isEqualTo(userId);
		assertThat(principal.get().username()).isEqualTo("hincha_fc");
		assertThat(principal.get().role()).isEqualTo(UserRole.USER);

		// Tampering signature must be rejected
		String[] parts = token.split("\\.");
		String tampered = parts[0] + "." + parts[1] + ".tamperedSignature";
		assertThat(service.verifyAccessToken(tampered)).isEmpty();

		// Advancing clock past 15m + 30s skew must reject expired token
		clockRef.set(T0.plusSeconds(16 * 60));
		assertThat(service.verifyAccessToken(token)).isEmpty();
	}
}
