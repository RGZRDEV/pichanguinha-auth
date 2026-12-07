package com.rigozdev.pichanguinha_auth.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.rigozdev.pichanguinha_auth.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class RsaKeyProvider {

	private static final Logger log = LoggerFactory.getLogger(RsaKeyProvider.class);

	private final String keyId;
	private final RSAKey signingKey;
	private final RSAKey publicKey;
	private final JWKSet publicJwkSet;

	@Autowired
	public RsaKeyProvider(AppProperties appProperties) {
		var authProps = appProperties.auth();
		var jwtProps = authProps.jwt();
		String configuredKid = jwtProps.keyId();
		this.keyId = (configuredKid != null && !configuredKid.isBlank())
				? configuredKid.trim()
				: "pichanguinha-auth-1";

		String rawPrivate = jwtProps.privateKeyPem();
		String rawPublic = jwtProps.publicKeyPem();

		if (rawPrivate == null || rawPrivate.isBlank()) {
			if (authProps.requireStaticKeys()) {
				throw new IllegalStateException(
						"APP_JWT_PRIVATE_KEY_PEM must be configured when app.auth.require-static-keys=true."
				);
			}
			log.warn("No static RSA private key configured; generating ephemeral 2048-bit RSA keypair (kid={}). "
					+ "Tokens will be invalidated on restart.", this.keyId);
			KeyPair generated = generateEphemeralKeyPair();
			this.signingKey = buildRsaKey((RSAPublicKey) generated.getPublic(), (RSAPrivateKey) generated.getPrivate(), this.keyId);
		} else {
			RSAPrivateKey priv = parsePrivateKey(rawPrivate);
			RSAPublicKey pub = (rawPublic != null && !rawPublic.isBlank())
					? parsePublicKey(rawPublic)
					: derivePublicKey(priv);
			this.signingKey = buildRsaKey(pub, priv, this.keyId);
		}

		this.publicKey = this.signingKey.toPublicJWK();
		this.publicJwkSet = new JWKSet(this.publicKey);
	}

	public RSAKey signingKey() {
		return signingKey;
	}

	public RSAKey publicKey() {
		return publicKey;
	}

	public JWKSet publicJwkSet() {
		return publicJwkSet;
	}

	public String keyId() {
		return keyId;
	}

	private static RSAKey buildRsaKey(RSAPublicKey pub, RSAPrivateKey priv, String kid) {
		return new RSAKey.Builder(pub)
				.privateKey(priv)
				.keyUse(KeyUse.SIGNATURE)
				.algorithm(JWSAlgorithm.RS256)
				.keyID(kid)
				.build();
	}

	private static KeyPair generateEphemeralKeyPair() {
		try {
			KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
			gen.initialize(2048);
			return gen.generateKeyPair();
		} catch (Exception ex) {
			throw new IllegalStateException("Failed to generate RSA keypair", ex);
		}
	}

	private static RSAPrivateKey parsePrivateKey(String rawInput) {
		try {
			byte[] der = decodePemOrBase64(rawInput, "PRIVATE KEY");
			KeyFactory kf = KeyFactory.getInstance("RSA");
			return (RSAPrivateKey) kf.generatePrivate(new PKCS8EncodedKeySpec(der));
		} catch (Exception ex) {
			throw new IllegalStateException("Invalid RSA PKCS8 private key in APP_JWT_PRIVATE_KEY_PEM", ex);
		}
	}

	private static RSAPublicKey parsePublicKey(String rawInput) {
		try {
			byte[] der = decodePemOrBase64(rawInput, "PUBLIC KEY");
			KeyFactory kf = KeyFactory.getInstance("RSA");
			return (RSAPublicKey) kf.generatePublic(new X509EncodedKeySpec(der));
		} catch (Exception ex) {
			throw new IllegalStateException("Invalid RSA X509 public key in APP_JWT_PUBLIC_KEY_PEM", ex);
		}
	}

	private static RSAPublicKey derivePublicKey(RSAPrivateKey privateKey) {
		if (!(privateKey instanceof RSAPrivateCrtKey crt)) {
			throw new IllegalStateException(
					"APP_JWT_PUBLIC_KEY_PEM is required when private key is not an RSAPrivateCrtKey."
			);
		}
		try {
			KeyFactory kf = KeyFactory.getInstance("RSA");
			return (RSAPublicKey) kf.generatePublic(
					new RSAPublicKeySpec(crt.getModulus(), crt.getPublicExponent())
			);
		} catch (Exception ex) {
			throw new IllegalStateException("Could not derive RSA public key from CRT private key", ex);
		}
	}

	private static byte[] decodePemOrBase64(String rawInput, String pemType) {
		String normalized = rawInput.trim().replace("\\n", "\n");
		if (!normalized.contains("-----BEGIN")) {
			byte[] maybePem = Base64.getDecoder().decode(normalized.replaceAll("\\s+", ""));
			String decodedText = new String(maybePem, StandardCharsets.UTF_8);
			if (decodedText.contains("-----BEGIN")) {
				normalized = decodedText;
			} else {
				return maybePem;
			}
		}
		String stripped = normalized
				.replace("-----BEGIN " + pemType + "-----", "")
				.replace("-----END " + pemType + "-----", "")
				.replaceAll("\\s+", "");
		return Base64.getDecoder().decode(stripped);
	}
}
