package com.rigozdev.pichanguinha_auth.repository;

import com.rigozdev.pichanguinha_auth.entity.PasswordResetToken;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {

	@EntityGraph(attributePaths = {"user"})
	Optional<PasswordResetToken> findByTokenHash(String tokenHash);

	List<PasswordResetToken> findByUserIdAndUsedAtIsNull(UUID userId);
}
