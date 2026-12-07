package com.rigozdev.pichanguinha_auth.service;

import com.rigozdev.pichanguinha_auth.dto.AdminUserResponse;
import com.rigozdev.pichanguinha_auth.dto.PageResponse;
import com.rigozdev.pichanguinha_auth.entity.RefreshToken;
import com.rigozdev.pichanguinha_auth.entity.UserAccount;
import com.rigozdev.pichanguinha_auth.entity.UserRole;
import com.rigozdev.pichanguinha_auth.exception.BadRequestException;
import com.rigozdev.pichanguinha_auth.exception.ResourceNotFoundException;
import com.rigozdev.pichanguinha_auth.repository.RefreshTokenRepository;
import com.rigozdev.pichanguinha_auth.repository.UserAccountRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminUserService {

	private final UserAccountRepository userRepository;
	private final RefreshTokenRepository refreshTokenRepository;

	public AdminUserService(
			UserAccountRepository userRepository,
			RefreshTokenRepository refreshTokenRepository
	) {
		this.userRepository = userRepository;
		this.refreshTokenRepository = refreshTokenRepository;
	}

	@Transactional(readOnly = true)
	public PageResponse<AdminUserResponse> listUsers(int page, int size, String query) {
		int safePage = Math.max(0, page);
		int safeSize = Math.min(50, Math.max(1, size));
		String normalizedQuery = query != null ? query.trim() : null;
		PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
		Page<AdminUserResponse> result = userRepository.searchUsers(normalizedQuery, pageable)
				.map(AdminUserResponse::from);
		return PageResponse.from(result);
	}

	@Transactional
	public AdminUserResponse updateRole(UUID targetUserId, UserRole newRole) {
		UserAccount target = userRepository.findById(targetUserId)
				.orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado."));
		if (target.getRole() == UserRole.ADMIN && newRole != UserRole.ADMIN && target.isEnabled()) {
			long activeAdmins = userRepository.countByRoleAndEnabledTrue(UserRole.ADMIN);
			if (activeAdmins <= 1) {
				throw new BadRequestException("No puedes quitar el rol ADMIN al último administrador activo.");
			}
		}
		target.updateRole(newRole, Instant.now());
		return AdminUserResponse.from(userRepository.save(target));
	}

	@Transactional
	public AdminUserResponse updateStatus(UUID actorUserId, UUID targetUserId, boolean enabled) {
		if (!enabled && targetUserId.equals(actorUserId)) {
			throw new BadRequestException("No puedes desactivar tu propia cuenta administrativa.");
		}
		UserAccount target = userRepository.findById(targetUserId)
				.orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado."));
		if (!enabled && target.getRole() == UserRole.ADMIN && target.isEnabled()) {
			long activeAdmins = userRepository.countByRoleAndEnabledTrue(UserRole.ADMIN);
			if (activeAdmins <= 1) {
				throw new BadRequestException("No puedes desactivar al último administrador activo.");
			}
		}

		Instant now = Instant.now();
		target.setEnabled(enabled, now);
		UserAccount saved = userRepository.save(target);

		if (!enabled) {
			List<RefreshToken> active = refreshTokenRepository.findByUserIdAndRevokedAtIsNull(targetUserId);
			for (RefreshToken token : active) {
				token.revoke(now);
			}
			refreshTokenRepository.saveAll(active);
		}
		return AdminUserResponse.from(saved);
	}
}
