package com.rigozdev.pichanguinha_auth.security;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.rigozdev.pichanguinha_auth.config.AppProperties;
import com.rigozdev.pichanguinha_auth.entity.UserAccount;
import com.rigozdev.pichanguinha_auth.entity.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class RsaJwtService {

	private static final long CLOCK_SKEW_SECONDS = 30L;

	private final RsaKeyProvider keyProvider;
	private final RSASSASigner signer;
	private final RSASSAVerifier verifier;
	private final String issuer;
	private final String audience;
	private final long accessTtlMinutes;
	private final Clock clock;

	@Autowired
	public RsaJwtService(RsaKeyProvider keyProvider, AppProperties appProperties) {
		this(keyProvider, appProperties, Clock.systemUTC());
	}

	RsaJwtService(RsaKeyProvider keyProvider, AppProperties appProperties, Clock clock) {
		this.keyProvider = keyProvider;
		this.clock = clock;
		var jwtProps = appProperties.auth().jwt();
		this.issuer = nonBlank(jwtProps.issuer(), "pichanguinha-auth");
		this.audience = nonBlank(jwtProps.audience(), "pichanguinha-fc");
		this.accessTtlMinutes = Math.max(1L, jwtProps.accessTtlMinutes());
		try {
			this.signer = new RSASSASigner(keyProvider.signingKey());
			this.verifier = new RSASSAVerifier(keyProvider.publicKey());
		} catch (Exception ex) {
			throw new IllegalStateException("Failed to initialize RSA JWT signer/verifier", ex);
		}
	}

	public String issueAccessToken(UserAccount user) {
		Instant now = clock.instant();
		Instant expiresAt = now.plusSeconds(accessTtlMinutes * 60L);

		JWTClaimsSet claims = new JWTClaimsSet.Builder()
				.issuer(issuer)
				.audience(audience)
				.subject(user.getId().toString())
				.jwtID(UUID.randomUUID().toString())
				.issueTime(Date.from(now))
				.expirationTime(Date.from(expiresAt))
				.claim("email", user.getEmail())
				.claim("username", user.getUsername())
				.claim("role", user.getRole().name())
				.build();

		JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
				.type(JOSEObjectType.JWT)
				.keyID(keyProvider.keyId())
				.build();

		SignedJWT jwt = new SignedJWT(header, claims);
		try {
			jwt.sign(signer);
			return jwt.serialize();
		} catch (Exception ex) {
			throw new IllegalStateException("Failed to sign RS256 access token", ex);
		}
	}

	public Optional<AuthPrincipal> verifyAccessToken(String token) {
		if (token == null || token.isBlank()) {
			return Optional.empty();
		}
		try {
			SignedJWT jwt = SignedJWT.parse(token.trim());
			if (!JWSAlgorithm.RS256.equals(jwt.getHeader().getAlgorithm())) {
				return Optional.empty();
			}
			if (!jwt.verify(verifier)) {
				return Optional.empty();
			}
			JWTClaimsSet claims = jwt.getJWTClaimsSet();
			if (!issuer.equals(claims.getIssuer())) {
				return Optional.empty();
			}
			Date exp = claims.getExpirationTime();
			if (exp == null) {
				return Optional.empty();
			}
			Instant now = clock.instant();
			if (exp.toInstant().plusSeconds(CLOCK_SKEW_SECONDS).isBefore(now)) {
				return Optional.empty();
			}

			UUID userId = UUID.fromString(claims.getSubject());
			String email = claims.getStringClaim("email");
			String username = claims.getStringClaim("username");
			String roleRaw = claims.getStringClaim("role");
			UserRole role = UserRole.valueOf(roleRaw);
			return Optional.of(new AuthPrincipal(userId, email, username, role));
		} catch (Exception ex) {
			return Optional.empty();
		}
	}

	private static String nonBlank(String value, String fallback) {
		return value != null && !value.isBlank() ? value.trim() : fallback;
	}
}
