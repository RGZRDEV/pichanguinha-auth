package com.rigozdev.pichanguinha_auth.dto;

import com.rigozdev.pichanguinha_auth.entity.UserAccount;
import com.rigozdev.pichanguinha_auth.entity.UserRole;
import java.time.Instant;
import java.util.UUID;

public record AdminUserResponse(
		UUID id,
		String email,
		String username,
		String displayName,
		UserRole role,
		boolean enabled,
		boolean totpEnabled,
		Instant createdAt,
		Instant lastLoginAt
) {
	public static AdminUserResponse from(UserAccount user) {
		return new AdminUserResponse(
				user.getId(),
				user.getEmail(),
				user.getUsername(),
				user.getDisplayName(),
				user.getRole(),
				user.isEnabled(),
				user.isTotpEnabled(),
				user.getCreatedAt(),
				user.getLastLoginAt()
		);
	}
}
