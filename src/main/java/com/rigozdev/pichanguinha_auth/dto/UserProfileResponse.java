package com.rigozdev.pichanguinha_auth.dto;

import com.rigozdev.pichanguinha_auth.entity.UserAccount;
import com.rigozdev.pichanguinha_auth.entity.UserRole;
import java.time.Instant;
import java.util.UUID;

public record UserProfileResponse(
		UUID id,
		String email,
		String username,
		String displayName,
		UserRole role,
		String preferredCompetitionCode,
		String bio,
		boolean totpEnabled,
		Instant createdAt,
		Instant lastLoginAt
) {
	public static UserProfileResponse from(UserAccount user) {
		return new UserProfileResponse(
				user.getId(),
				user.getEmail(),
				user.getUsername(),
				user.getDisplayName(),
				user.getRole(),
				user.getPreferredCompetitionCode(),
				user.getBio(),
				user.isTotpEnabled(),
				user.getCreatedAt(),
				user.getLastLoginAt()
		);
	}
}
