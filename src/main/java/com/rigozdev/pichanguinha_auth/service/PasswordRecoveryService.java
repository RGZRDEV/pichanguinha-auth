package com.rigozdev.pichanguinha_auth.service;

import com.rigozdev.pichanguinha_auth.config.AppProperties;
import com.rigozdev.pichanguinha_auth.entity.PasswordResetToken;
import com.rigozdev.pichanguinha_auth.entity.RefreshToken;
import com.rigozdev.pichanguinha_auth.entity.UserAccount;
import com.rigozdev.pichanguinha_auth.exception.BadRequestException;
import com.rigozdev.pichanguinha_auth.mail.EmailSender;
import com.rigozdev.pichanguinha_auth.repository.PasswordResetTokenRepository;
import com.rigozdev.pichanguinha_auth.repository.RefreshTokenRepository;
import com.rigozdev.pichanguinha_auth.repository.UserAccountRepository;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordRecoveryService {

	private static final Duration RESET_TOKEN_TTL = Duration.ofMinutes(30);

	private final UserAccountRepository userRepository;
	private final PasswordResetTokenRepository resetTokenRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final PasswordEncoder passwordEncoder;
	private final EmailSender emailSender;
	private final String frontendBaseUrl;
	private final Clock clock;

	@Autowired
	public PasswordRecoveryService(
			UserAccountRepository userRepository,
			PasswordResetTokenRepository resetTokenRepository,
			RefreshTokenRepository refreshTokenRepository,
			PasswordEncoder passwordEncoder,
			EmailSender emailSender,
			AppProperties appProperties
	) {
		this(
				userRepository,
				resetTokenRepository,
				refreshTokenRepository,
				passwordEncoder,
				emailSender,
				appProperties,
				Clock.systemUTC()
		);
	}

	PasswordRecoveryService(
			UserAccountRepository userRepository,
			PasswordResetTokenRepository resetTokenRepository,
			RefreshTokenRepository refreshTokenRepository,
			PasswordEncoder passwordEncoder,
			EmailSender emailSender,
			AppProperties appProperties,
			Clock clock
	) {
		this.userRepository = userRepository;
		this.resetTokenRepository = resetTokenRepository;
		this.refreshTokenRepository = refreshTokenRepository;
		this.passwordEncoder = passwordEncoder;
		this.emailSender = emailSender;
		String configuredBase = appProperties.auth().frontendBaseUrl();
		this.frontendBaseUrl = (configuredBase != null && !configuredBase.isBlank())
				? configuredBase.trim().replaceAll("/+$", "")
				: "http://localhost:5173";
		this.clock = clock;
	}

	@Transactional
	public void requestPasswordReset(String rawEmail) {
		String email = rawEmail.trim().toLowerCase(Locale.ROOT);
		UserAccount user = userRepository.findByEmailIgnoreCase(email).orElse(null);
		if (user == null || !user.isEnabled()) {
			// Respuesta silenciosa para evitar enumeración de correos
			return;
		}

		Instant now = clock.instant();
		List<PasswordResetToken> previousTokens = resetTokenRepository.findByUserIdAndUsedAtIsNull(user.getId());
		for (PasswordResetToken oldToken : previousTokens) {
			oldToken.markUsed(now);
		}
		if (!previousTokens.isEmpty()) {
			resetTokenRepository.saveAll(previousTokens);
		}

		String rawToken = AuthService.generateOpaqueToken();
		String tokenHash = AuthService.sha256Hex(rawToken);
		PasswordResetToken resetToken = new PasswordResetToken(
				UUID.randomUUID(),
				user,
				tokenHash,
				now.plus(RESET_TOKEN_TTL),
				now
		);
		resetTokenRepository.save(resetToken);

		String resetUrl = frontendBaseUrl + "/reset-password?token="
				+ URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
		emailSender.sendPasswordResetEmail(user.getEmail(), user.getDisplayName(), resetUrl);
	}

	@Transactional
	public void resetPassword(String rawToken, String newPassword) {
		PasswordPolicy.validateStrongPassword(newPassword);

		String tokenHash = AuthService.sha256Hex(rawToken.trim());
		PasswordResetToken token = resetTokenRepository.findByTokenHash(tokenHash)
				.orElseThrow(() -> new BadRequestException("El enlace de recuperación es inválido o expiró."));

		Instant now = clock.instant();
		if (!token.isUsable(now)) {
			throw new BadRequestException("El enlace de recuperación ya fue utilizado o expiró.");
		}

		UserAccount user = token.getUser();
		if (!user.isEnabled()) {
			throw new BadRequestException("La cuenta asociada está deshabilitada.");
		}

		token.markUsed(now);
		resetTokenRepository.save(token);

		user.changePasswordHash(passwordEncoder.encode(newPassword), now);
		userRepository.save(user);

		List<RefreshToken> activeSessions = refreshTokenRepository.findByUserIdAndRevokedAtIsNull(user.getId());
		for (RefreshToken session : activeSessions) {
			session.revoke(now);
		}
		if (!activeSessions.isEmpty()) {
			refreshTokenRepository.saveAll(activeSessions);
		}
	}
}
