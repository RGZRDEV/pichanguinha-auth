package com.rigozdev.pichanguinha_auth.service;

import com.rigozdev.pichanguinha_auth.config.AppProperties;
import com.rigozdev.pichanguinha_auth.dto.AuthTokenResponse;
import com.rigozdev.pichanguinha_auth.dto.LoginRequest;
import com.rigozdev.pichanguinha_auth.dto.RegisterRequest;
import com.rigozdev.pichanguinha_auth.dto.UserProfileResponse;
import com.rigozdev.pichanguinha_auth.entity.RefreshToken;
import com.rigozdev.pichanguinha_auth.entity.UserAccount;
import com.rigozdev.pichanguinha_auth.entity.UserRole;
import com.rigozdev.pichanguinha_auth.exception.ConflictException;
import com.rigozdev.pichanguinha_auth.exception.UnauthorizedException;
import com.rigozdev.pichanguinha_auth.repository.RefreshTokenRepository;
import com.rigozdev.pichanguinha_auth.repository.UserAccountRepository;
import com.rigozdev.pichanguinha_auth.security.RsaJwtService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

	private static final Logger log = LoggerFactory.getLogger(AuthService.class);
	private static final SecureRandom SECURE_RANDOM = new SecureRandom();
	private static final HexFormat HEX = HexFormat.of();

	private final UserAccountRepository userRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final PasswordEncoder passwordEncoder;
	private final RsaJwtService jwtService;
	private final TwoFactorService twoFactorService;
	private final AppProperties appProperties;
	private final Clock clock;

	@Autowired
	public AuthService(
			UserAccountRepository userRepository,
			RefreshTokenRepository refreshTokenRepository,
			PasswordEncoder passwordEncoder,
			RsaJwtService jwtService,
			TwoFactorService twoFactorService,
			AppProperties appProperties
	) {
		this(
				userRepository,
				refreshTokenRepository,
				passwordEncoder,
				jwtService,
				twoFactorService,
				appProperties,
				Clock.systemUTC()
		);
	}

	AuthService(
			UserAccountRepository userRepository,
			RefreshTokenRepository refreshTokenRepository,
			PasswordEncoder passwordEncoder,
			RsaJwtService jwtService,
			TwoFactorService twoFactorService,
			AppProperties appProperties,
			Clock clock
	) {
		this.userRepository = userRepository;
		this.refreshTokenRepository = refreshTokenRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.twoFactorService = twoFactorService;
		this.appProperties = appProperties;
		this.clock = clock;
	}

	@Transactional
	public AuthSessionResult register(RegisterRequest req, String userAgent, String ipAddress) {
		String email = req.email().trim().toLowerCase(Locale.ROOT);
		String username = req.username().trim();
		String displayName = req.displayName().trim();

		PasswordPolicy.validateStrongPassword(req.password());

		if (userRepository.existsByEmailIgnoreCase(email)) {
			throw new ConflictException("Ya existe una cuenta registrada con ese correo.");
		}
		if (userRepository.existsByUsernameIgnoreCase(username)) {
			throw new ConflictException("Ese nombre de usuario ya está en uso.");
		}

		Instant now = clock.instant();
		UserRole assignedRole = isBootstrapAdminEmail(email) ? UserRole.ADMIN : UserRole.USER;
		String encodedPassword = passwordEncoder.encode(req.password());

		UserAccount user = new UserAccount(
				UUID.randomUUID(),
				email,
				username,
				displayName,
				encodedPassword,
				assignedRole,
				now
		);
		user.recordLogin(now);
		user = userRepository.save(user);

		return issueSession(user, UUID.randomUUID(), userAgent, ipAddress, now);
	}

	@Transactional
	public AuthSessionResult login(LoginRequest req, String userAgent, String ipAddress) {
		String identifier = req.identifier().trim();
		UserAccount user = userRepository.findByEmailIgnoreCase(identifier.toLowerCase(Locale.ROOT))
				.or(() -> userRepository.findByUsernameIgnoreCase(identifier))
				.orElse(null);

		if (user == null || !user.isEnabled() || !passwordEncoder.matches(req.password(), user.getPasswordHash())) {
			throw new UnauthorizedException("Credenciales inválidas.");
		}

		Instant now = clock.instant();
		if (user.isTotpEnabled()) {
			String challengeToken = jwtService.issueTwoFactorChallengeToken(user);
			return new AuthSessionResult(AuthTokenResponse.twoFactorRequired(challengeToken), null, null);
		}

		user.recordLogin(now);
		userRepository.save(user);

		return issueSession(user, UUID.randomUUID(), userAgent, ipAddress, now);
	}

	@Transactional
	public AuthSessionResult verifyTwoFactorLogin(
			String challengeToken,
			String code,
			String userAgent,
			String ipAddress
	) {
		UUID userId = jwtService.verifyTwoFactorChallengeToken(challengeToken)
				.orElseThrow(() -> new UnauthorizedException("La sesión de verificación 2FA expiró o es inválida."));

		UserAccount user = userRepository.findById(userId)
				.orElseThrow(() -> new UnauthorizedException("Credenciales inválidas."));

		if (!user.isEnabled() || !user.isTotpEnabled()) {
			throw new UnauthorizedException("La verificación en dos pasos no está disponible para esta cuenta.");
		}
		if (!twoFactorService.verifyTotpOrConsumeRecoveryCode(user, code)) {
			throw new UnauthorizedException("Código de verificación 2FA inválido.");
		}

		Instant now = clock.instant();
		user.recordLogin(now);
		userRepository.save(user);

		return issueSession(user, UUID.randomUUID(), userAgent, ipAddress, now);
	}

	@Transactional(noRollbackFor = UnauthorizedException.class)
	public AuthSessionResult refresh(String rawRefreshToken, String userAgent, String ipAddress) {
		if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
			throw new UnauthorizedException("No se encontró cookie de sesión.");
		}

		String hash = sha256Hex(rawRefreshToken);
		RefreshToken existing = refreshTokenRepository.findByTokenHash(hash)
				.orElseThrow(() -> new UnauthorizedException("Sesión inválida o expirada."));

		Instant now = clock.instant();
		if (existing.isRevoked()) {
			long graceSeconds = Math.max(0L, appProperties.auth().jwt().refreshGraceSeconds());
			boolean withinGrace = existing.getReplacedById() != null
					&& graceSeconds > 0
					&& Duration.between(existing.getRevokedAt(), now).toSeconds() <= graceSeconds;
			if (!withinGrace) {
				log.warn("Refresh token reuse detected for family {}; revoking all sessions in family", existing.getFamilyId());
				revokeFamily(existing.getFamilyId(), now);
			}
			throw new UnauthorizedException("Sesión revocada. Inicia sesión nuevamente.");
		}

		if (existing.isExpired(now)) {
			existing.revoke(now);
			refreshTokenRepository.save(existing);
			throw new UnauthorizedException("La sesión expiró. Inicia sesión nuevamente.");
		}

		UserAccount user = existing.getUser();
		if (!user.isEnabled()) {
			revokeFamily(existing.getFamilyId(), now);
			throw new UnauthorizedException("La cuenta está deshabilitada.");
		}

		AuthSessionResult rotated = issueSession(user, existing.getFamilyId(), userAgent, ipAddress, now);
		existing.markRotated(rotated.refreshTokenId(), now);
		refreshTokenRepository.save(existing);
		return rotated;
	}

	@Transactional
	public void logout(String rawRefreshToken) {
		if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
			return;
		}
		String hash = sha256Hex(rawRefreshToken);
		refreshTokenRepository.findByTokenHash(hash).ifPresent(token -> revokeFamily(token.getFamilyId(), clock.instant()));
	}

	@Transactional
	public void logoutAll(UUID userId) {
		Instant now = clock.instant();
		List<RefreshToken> active = refreshTokenRepository.findByUserIdAndRevokedAtIsNull(userId);
		for (RefreshToken token : active) {
			token.revoke(now);
		}
		refreshTokenRepository.saveAll(active);
	}

	public static String sha256Hex(String rawToken) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] bytes = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
			return HEX.formatHex(bytes);
		} catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 unavailable", ex);
		}
	}

	private AuthSessionResult issueSession(
			UserAccount user,
			UUID familyId,
			String userAgent,
			String ipAddress,
			Instant now
	) {
		String rawRefreshToken = generateOpaqueToken();
		String tokenHash = sha256Hex(rawRefreshToken);
		long ttlDays = Math.max(1L, appProperties.auth().jwt().refreshTtlDays());
		Instant expiresAt = now.plus(Duration.ofDays(ttlDays));

		RefreshToken entity = new RefreshToken(
				UUID.randomUUID(),
				user,
				tokenHash,
				familyId,
				truncate(userAgent, 255),
				truncate(ipAddress, 64),
				expiresAt,
				now
		);
		entity = refreshTokenRepository.save(entity);

		String accessToken = jwtService.issueAccessToken(user);
		AuthTokenResponse payload = AuthTokenResponse.authenticated(accessToken, UserProfileResponse.from(user));
		return new AuthSessionResult(payload, rawRefreshToken, entity.getId());
	}

	private void revokeFamily(UUID familyId, Instant now) {
		List<RefreshToken> familyTokens = refreshTokenRepository.findByFamilyIdAndRevokedAtIsNull(familyId);
		if (familyTokens.isEmpty()) {
			return;
		}
		for (RefreshToken t : familyTokens) {
			t.revoke(now);
		}
		refreshTokenRepository.saveAll(familyTokens);
	}

	private boolean isBootstrapAdminEmail(String normalizedEmail) {
		String configured = appProperties.auth().bootstrapAdminEmail();
		return configured != null
				&& !configured.isBlank()
				&& normalizedEmail.equalsIgnoreCase(configured.trim());
	}

	public static String generateOpaqueToken() {
		byte[] bytes = new byte[32];
		SECURE_RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private static String truncate(String val, int max) {
		if (val == null || val.isBlank()) {
			return null;
		}
		String trimmed = val.trim();
		return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
	}

	public record AuthSessionResult(
			AuthTokenResponse response,
			String rawRefreshToken,
			UUID refreshTokenId
	) {}
}
