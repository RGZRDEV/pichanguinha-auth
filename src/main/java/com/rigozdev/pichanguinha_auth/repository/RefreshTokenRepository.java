package com.rigozdev.pichanguinha_auth.repository;

import com.rigozdev.pichanguinha_auth.entity.RefreshToken;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

	@EntityGraph(attributePaths = {"user"})
	Optional<RefreshToken> findByTokenHash(String tokenHash);

	List<RefreshToken> findByUserIdAndRevokedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(
			UUID userId,
			Instant now
	);

	Optional<RefreshToken> findByIdAndUserId(UUID id, UUID userId);

	List<RefreshToken> findByFamilyIdAndRevokedAtIsNull(UUID familyId);

	List<RefreshToken> findByUserIdAndRevokedAtIsNull(UUID userId);
}
