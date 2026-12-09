package com.rigozdev.pichanguinha_auth.service;

import com.rigozdev.pichanguinha_auth.dto.ChangePasswordRequest;
import com.rigozdev.pichanguinha_auth.dto.SessionInfoResponse;
import com.rigozdev.pichanguinha_auth.dto.UpdatePreferencesRequest;
import com.rigozdev.pichanguinha_auth.dto.UpdateProfileRequest;
import com.rigozdev.pichanguinha_auth.dto.UserProfileResponse;
import com.rigozdev.pichanguinha_auth.entity.RefreshToken;
import com.rigozdev.pichanguinha_auth.entity.UserAccount;
import com.rigozdev.pichanguinha_auth.exception.BadRequestException;
import com.rigozdev.pichanguinha_auth.exception.ResourceNotFoundException;
import com.rigozdev.pichanguinha_auth.repository.RefreshTokenRepository;
import com.rigozdev.pichanguinha_auth.repository.UserAccountRepository;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserProfileService {

	private final UserAccountRepository userRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final PasswordEncoder passwordEncoder;

	public UserProfileService(
			UserAccountRepository userRepository,
			RefreshTokenRepository refreshTokenRepository,
			PasswordEncoder passwordEncoder
	) {
		this.userRepository = userRepository;
		this.refreshTokenRepository = refreshTokenRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@Transactional(readOnly = true)
	public UserProfileResponse getProfile(UUID userId) {
		UserAccount user = findUser(userId);
		return UserProfileResponse.from(user);
	}

	@Transactional
	public UserProfileResponse updateProfile(UUID userId, UpdateProfileRequest req) {
		UserAccount user = findUser(userId);
		Instant now = Instant.now();
		String bio = req.bio() != null && !req.bio().isBlank() ? req.bio().trim() : null;
		String preferred = req.preferredCompetitionCode() != null && !req.preferredCompetitionCode().isBlank()
				? req.preferredCompetitionCode().trim().toUpperCase(Locale.ROOT)
				: null;
		user.updateProfile(req.displayName().trim(), bio, preferred, now);
		if (req.timeFormat() != null || req.preferredTheme() != null) {
			user.updatePreferences(req.timeFormat(), req.preferredTheme(), now);
		}
		return UserProfileResponse.from(userRepository.save(user));
	}

	@Transactional
	public UserProfileResponse updatePreferences(UUID userId, UpdatePreferencesRequest req) {
		UserAccount user = findUser(userId);
		Instant now = Instant.now();
		user.updatePreferences(req.timeFormat(), req.preferredTheme(), now);
		if (req.preferredCompetitionCode() != null) {
			String preferred = !req.preferredCompetitionCode().isBlank()
					? req.preferredCompetitionCode().trim().toUpperCase(Locale.ROOT)
					: null;
			user.setPreferredCompetitionCode(preferred, now);
		}
		return UserProfileResponse.from(userRepository.save(user));
	}

	@Transactional
	public void changePassword(UUID userId, ChangePasswordRequest req) {
		UserAccount user = findUser(userId);
		if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
			throw new BadRequestException("La contraseña actual es incorrecta.");
		}
		PasswordPolicy.validateStrongPassword(req.newPassword());
		if (passwordEncoder.matches(req.newPassword(), user.getPasswordHash())) {
			throw new BadRequestException("La nueva contraseña debe ser diferente a la actual.");
		}

		Instant now = Instant.now();
		user.changePasswordHash(passwordEncoder.encode(req.newPassword()), now);
		userRepository.save(user);

		List<RefreshToken> active = refreshTokenRepository.findByUserIdAndRevokedAtIsNull(userId);
		for (RefreshToken token : active) {
			token.revoke(now);
		}
		refreshTokenRepository.saveAll(active);
	}

	@Transactional(readOnly = true)
	public List<SessionInfoResponse> listSessions(UUID userId, String currentRawRefreshToken) {
		Instant now = Instant.now();
		String currentHash = (currentRawRefreshToken != null && !currentRawRefreshToken.isBlank())
				? AuthService.sha256Hex(currentRawRefreshToken)
				: null;

		return refreshTokenRepository
				.findByUserIdAndRevokedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(userId, now)
				.stream()
				.map(t -> new SessionInfoResponse(
						t.getId(),
						t.getUserAgent(),
						t.getIpAddress(),
						t.getCreatedAt(),
						t.getExpiresAt(),
						currentHash != null && currentHash.equals(t.getTokenHash())
				))
				.toList();
	}

	@Transactional
	public void revokeSession(UUID userId, UUID sessionId) {
		RefreshToken token = refreshTokenRepository.findByIdAndUserId(sessionId, userId)
				.orElseThrow(() -> new ResourceNotFoundException("Sesión no encontrada."));
		Instant now = Instant.now();
		List<RefreshToken> family = refreshTokenRepository.findByFamilyIdAndRevokedAtIsNull(token.getFamilyId());
		for (RefreshToken item : family) {
			item.revoke(now);
		}
		refreshTokenRepository.saveAll(family);
	}

	private UserAccount findUser(UUID userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado."));
	}
}
