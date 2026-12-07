package com.rigozdev.pichanguinha_auth.security;

import com.rigozdev.pichanguinha_auth.config.AppProperties;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class TotpService {

	private static final Logger log = LoggerFactory.getLogger(TotpService.class);
	private static final SecureRandom SECURE_RANDOM = new SecureRandom();
	private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
	private static final String RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
	private static final String CIPHER_PREFIX = "v1:";
	private static final int GCM_IV_LENGTH = 12;
	private static final int GCM_TAG_BITS = 128;
	private static final long STEP_SECONDS = 30L;
	private static final int TOTP_DIGITS = 6;
	private static final int[] POW10 = {1, 10, 100, 1000, 10000, 100000, 1000000};

	private final SecretKey encryptionKey;
	private final String issuer;

	public TotpService(AppProperties appProperties) {
		var auth = appProperties.auth();
		var totp = auth.totp();
		this.issuer = (totp != null && totp.issuer() != null && !totp.issuer().isBlank())
				? totp.issuer().trim()
				: "Pichanguinha FC";

		String rawKey = totp != null ? totp.encryptionKey() : null;
		if (rawKey == null || rawKey.isBlank()) {
			if (auth.requireStaticKeys()) {
				throw new IllegalStateException(
						"APP_TOTP_ENCRYPTION_KEY must be configured when app.auth.require-static-keys=true."
				);
			}
			byte[] ephemeral = new byte[32];
			SECURE_RANDOM.nextBytes(ephemeral);
			this.encryptionKey = new SecretKeySpec(ephemeral, "AES");
			log.warn("No static APP_TOTP_ENCRYPTION_KEY configured; generated ephemeral AES-256 key in memory.");
		} else {
			byte[] keyBytes;
			try {
				keyBytes = Base64.getDecoder().decode(rawKey.trim());
			} catch (IllegalArgumentException ex) {
				throw new IllegalStateException("APP_TOTP_ENCRYPTION_KEY must be valid Base64.", ex);
			}
			if (keyBytes.length != 32) {
				throw new IllegalStateException("APP_TOTP_ENCRYPTION_KEY must decode to exactly 32 bytes (AES-256).");
			}
			this.encryptionKey = new SecretKeySpec(keyBytes, "AES");
		}
	}

	public String getIssuer() {
		return issuer;
	}

	public String generateBase32Secret() {
		byte[] bytes = new byte[20];
		SECURE_RANDOM.nextBytes(bytes);
		return base32Encode(bytes);
	}

	public String encryptSecret(String plainBase32) {
		try {
			byte[] iv = new byte[GCM_IV_LENGTH];
			SECURE_RANDOM.nextBytes(iv);

			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.ENCRYPT_MODE, encryptionKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
			byte[] encrypted = cipher.doFinal(plainBase32.getBytes(StandardCharsets.UTF_8));

			byte[] combined = new byte[iv.length + encrypted.length];
			System.arraycopy(iv, 0, combined, 0, iv.length);
			System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
			return CIPHER_PREFIX + Base64.getEncoder().encodeToString(combined);
		} catch (Exception ex) {
			throw new IllegalStateException("Failed to encrypt TOTP secret", ex);
		}
	}

	public String decryptSecret(String cipherText) {
		if (cipherText == null || !cipherText.startsWith(CIPHER_PREFIX)) {
			throw new IllegalStateException("Unsupported TOTP secret format");
		}
		try {
			byte[] combined = Base64.getDecoder().decode(cipherText.substring(CIPHER_PREFIX.length()));
			byte[] iv = Arrays.copyOfRange(combined, 0, GCM_IV_LENGTH);
			byte[] encrypted = Arrays.copyOfRange(combined, GCM_IV_LENGTH, combined.length);

			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.DECRYPT_MODE, encryptionKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
			byte[] plain = cipher.doFinal(encrypted);
			return new String(plain, StandardCharsets.UTF_8);
		} catch (Exception ex) {
			throw new IllegalStateException("Failed to decrypt TOTP secret", ex);
		}
	}

	public String buildOtpAuthUri(String accountEmail, String base32Secret) {
		String label = urlEncode(issuer) + ":" + urlEncode(accountEmail);
		return "otpauth://totp/" + label
				+ "?secret=" + urlEncode(base32Secret)
				+ "&issuer=" + urlEncode(issuer)
				+ "&algorithm=SHA1&digits=" + TOTP_DIGITS
				+ "&period=" + STEP_SECONDS;
	}

	public String generateCode(String base32Secret, Instant instant) {
		long counter = Math.floorDiv(instant.getEpochSecond(), STEP_SECONDS);
		byte[] secretBytes = base32Decode(base32Secret);
		byte[] counterBytes = ByteBuffer.allocate(8).putLong(counter).array();
		try {
			Mac mac = Mac.getInstance("HmacSHA1");
			mac.init(new SecretKeySpec(secretBytes, "HmacSHA1"));
			byte[] hmac = mac.doFinal(counterBytes);
			int offset = hmac[hmac.length - 1] & 0x0F;
			int binary = ((hmac[offset] & 0x7F) << 24)
					| ((hmac[offset + 1] & 0xFF) << 16)
					| ((hmac[offset + 2] & 0xFF) << 8)
					| (hmac[offset + 3] & 0xFF);
			int otp = binary % POW10[TOTP_DIGITS];
			return String.format("%06d", otp);
		} catch (Exception ex) {
			throw new IllegalStateException("Failed to generate TOTP code", ex);
		}
	}

	public boolean verifyCode(String base32Secret, String rawCode, Instant now) {
		if (base32Secret == null || base32Secret.isBlank() || rawCode == null) {
			return false;
		}
		String clean = rawCode.trim().replaceAll("[\\s-]+", "");
		if (!clean.matches("\\d{6}")) {
			return false;
		}
		byte[] providedBytes = clean.getBytes(StandardCharsets.UTF_8);
		boolean matched = false;
		for (int offset = -1; offset <= 1; offset++) {
			String expected = generateCode(base32Secret, now.plusSeconds(offset * STEP_SECONDS));
			if (MessageDigest.isEqual(providedBytes, expected.getBytes(StandardCharsets.UTF_8))) {
				matched = true;
			}
		}
		return matched;
	}

	public List<String> generateRecoveryCodes(int count) {
		List<String> codes = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			StringBuilder sb = new StringBuilder(9);
			for (int j = 0; j < 8; j++) {
				if (j == 4) {
					sb.append('-');
				}
				sb.append(RECOVERY_ALPHABET.charAt(SECURE_RANDOM.nextInt(RECOVERY_ALPHABET.length())));
			}
			codes.add(sb.toString());
		}
		return codes;
	}

	public static String normalizeRecoveryCode(String rawCode) {
		if (rawCode == null) {
			return "";
		}
		return rawCode.trim().replaceAll("[\\s-]+", "").toUpperCase();
	}

	private static String base32Encode(byte[] data) {
		StringBuilder out = new StringBuilder((data.length * 8 + 4) / 5);
		int buffer = 0;
		int bitsLeft = 0;
		for (byte b : data) {
			buffer = (buffer << 8) | (b & 0xFF);
			bitsLeft += 8;
			while (bitsLeft >= 5) {
				out.append(BASE32_ALPHABET.charAt((buffer >> (bitsLeft - 5)) & 0x1F));
				bitsLeft -= 5;
			}
		}
		if (bitsLeft > 0) {
			out.append(BASE32_ALPHABET.charAt((buffer << (5 - bitsLeft)) & 0x1F));
		}
		return out.toString();
	}

	private static byte[] base32Decode(String base32) {
		String clean = base32.trim().replace("=", "").replaceAll("\\s+", "").toUpperCase();
		int buffer = 0;
		int bitsLeft = 0;
		byte[] out = new byte[(clean.length() * 5) / 8];
		int idx = 0;
		for (int i = 0; i < clean.length(); i++) {
			int val = BASE32_ALPHABET.indexOf(clean.charAt(i));
			if (val < 0) {
				throw new IllegalArgumentException("Invalid Base32 character in TOTP secret");
			}
			buffer = (buffer << 5) | val;
			bitsLeft += 5;
			if (bitsLeft >= 8) {
				out[idx++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
				bitsLeft -= 8;
			}
		}
		return Arrays.copyOf(out, idx);
	}

	private static String urlEncode(String value) {
		return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
	}
}
