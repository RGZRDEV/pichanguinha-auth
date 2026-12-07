package com.rigozdev.pichanguinha_auth.service;

import com.rigozdev.pichanguinha_auth.dto.RecoveryCodesResponse;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorActionRequest;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorEnableResponse;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorSetupResponse;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorStatusResponse;
import com.rigozdev.pichanguinha_auth.entity.UserAccount;
import com.rigozdev.pichanguinha_auth.entity.UserRecoveryCode;
import com.rigozdev.pichanguinha_auth.exception.BadRequestException;
import com.rigozdev.pichanguinha_auth.exception.ResourceNotFoundException;
import com.rigozdev.pichanguinha_auth.exception.UnauthorizedException;
import com.rigozdev.pichanguinha_auth.repository.UserAccountRepository;
import com.rigozdev.pichanguinha_auth.repository.UserRecoveryCodeRepository;
import com.rigozdev.pichanguinha_auth.security.TotpService;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TwoFactorService {

	private static final int RECOVERY_CODES_COUNT = 8;

	private final UserAccountRepository userRepository;
	private final UserRecoveryCodeRepository recoveryCodeRepository;
	private final PasswordEncoder passwordEncoder;
	private final TotpService totpService;
	private final Clock clock;

	@Autowired
	public TwoFactorService(
			UserAccountRepository userRepository,
			UserRecoveryCodeRepository recoveryCodeRepository,
			PasswordEncoder passwordEncoder,
			TotpService totpService
	) {
		this(userRepository, recoveryCodeRepository, passwordEncoder, totpService, Clock.systemUTC());
	}

	TwoFactorService(
			UserAccountRepository userRepository,
			UserRecoveryCodeRepository recoveryCodeRepository,
			PasswordEncoder passwordEncoder,
			TotpService totpService,
			Clock clock
	) {
		this.userRepository = userRepository;
		this.recoveryCodeRepository = recoveryCodeRepository;
		this.passwordEncoder = passwordEncoder;
		this.totpService = totpService;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public TwoFactorStatusResponse getStatus(UUID userId) {
		UserAccount user = findUser(userId);
		long remaining = user.isTotpEnabled() ? recoveryCodeRepository.countByUserIdAndUsedAtIsNull(userId) : 0L;
		return new TwoFactorStatusResponse(user.isTotpEnabled(), remaining);
	}

	@Transactional
	public TwoFactorSetupResponse initiateSetup(UUID userId) {
		UserAccount user = findUser(userId);
		if (user.isTotpEnabled()) {
			throw new BadRequestException("La verificación en dos pasos ya está activa en tu cuenta.");
		}
		String secret = totpService.generateBase32Secret();
		String encrypted = totpService.encryptSecret(secret);
		user.setPendingTotpSecret(encrypted, clock.instant());
		userRepository.save(user);

		String uri = totpService.buildOtpAuthUri(user.getEmail(), secret);
		return new TwoFactorSetupResponse(secret, uri, totpService.getIssuer(), user.getEmail());
	}

	@Transactional
	public TwoFactorEnableResponse enableTwoFactor(UUID userId, String code) {
		UserAccount user = findUser(userId);
		if (user.isTotpEnabled()) {
			throw new BadRequestException("La verificación en dos pasos ya está activa.");
		}
		if (user.getTotpSecretEncrypted() == null || user.getTotpSecretEncrypted().isBlank()) {
			throw new BadRequestException("Primero debes iniciar la configuración de 2FA.");
		}

		String secret = totpService.decryptSecret(user.getTotpSecretEncrypted());
		Instant now = clock.instant();
		if (!totpService.verifyCode(secret, code, now)) {
			throw new BadRequestException("El código de verificación TOTP es inválido o expiró.");
		}

		user.enableTotp(now);
		userRepository.save(user);
		List<String> recoveryCodes = replaceRecoveryCodes(user, now);
		return new TwoFactorEnableResponse(true, recoveryCodes);
	}

	@Transactional
	public void disableTwoFactor(UUID userId, TwoFactorActionRequest request) {
		UserAccount user = findUser(userId);
		if (!user.isTotpEnabled()) {
			throw new BadRequestException("La verificación en dos pasos no está activa.");
		}
		verifyCurrentPasswordAndCode(user, request.currentPassword(), request.code(), clock.instant());

		user.disableTotp(clock.instant());
		userRepository.save(user);
		recoveryCodeRepository.deleteByUserId(userId);
	}

	@Transactional
	public RecoveryCodesResponse regenerateRecoveryCodes(UUID userId, TwoFactorActionRequest request) {
		UserAccount user = findUser(userId);
		if (!user.isTotpEnabled()) {
			throw new BadRequestException("Debes activar 2FA antes de regenerar códigos de respaldo.");
		}
		Instant now = clock.instant();
		verifyCurrentPasswordAndCode(user, request.currentPassword(), request.code(), now);
		return new RecoveryCodesResponse(replaceRecoveryCodes(user, now));
	}

	@Transactional
	public boolean verifyTotpOrConsumeRecoveryCode(UserAccount user, String rawCode) {
		if (!user.isTotpEnabled() || user.getTotpSecretEncrypted() == null || rawCode == null || rawCode.isBlank()) {
			return false;
		}
		Instant now = clock.instant();
		String plainSecret = totpService.decryptSecret(user.getTotpSecretEncrypted());
		if (totpService.verifyCode(plainSecret, rawCode, now)) {
			return true;
		}

		String normalized = TotpService.normalizeRecoveryCode(rawCode);
		if (normalized.length() != 8) {
			return false;
		}

		List<UserRecoveryCode> unusedCodes = recoveryCodeRepository.findByUserIdAndUsedAtIsNull(user.getId());
		for (UserRecoveryCode candidate : unusedCodes) {
			if (passwordEncoder.matches(normalized, candidate.getCodeHash())) {
				candidate.markUsed(now);
				recoveryCodeRepository.save(candidate);
				return true;
			}
		}
		return false;
	}

	private void verifyCurrentPasswordAndCode(UserAccount user, String currentPassword, String code, Instant now) {
		if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
			throw new UnauthorizedException("La contraseña actual es incorrecta.");
		}
		if (!verifyTotpOrConsumeRecoveryCode(user, code)) {
			throw new UnauthorizedException("El código 2FA o código de respaldo es inválido.");
		}
	}

	private List<String> replaceRecoveryCodes(UserAccount user, Instant now) {
		recoveryCodeRepository.deleteByUserId(user.getId());
		List<String> plainCodes = totpService.generateRecoveryCodes(RECOVERY_CODES_COUNT);
		List<UserRecoveryCode> entities = plainCodes.stream()
				.map(code -> new UserRecoveryCode(
						UUID.randomUUID(),
						user,
						passwordEncoder.encode(TotpService.normalizeRecoveryCode(code)),
						now
				))
				.toList();
		recoveryCodeRepository.saveAll(entities);
		return plainCodes;
	}

	private UserAccount findUser(UUID userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado."));
	}
}
