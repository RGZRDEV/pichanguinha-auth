package com.rigozdev.pichanguinha_auth.repository;

import com.rigozdev.pichanguinha_auth.entity.UserRecoveryCode;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRecoveryCodeRepository extends JpaRepository<UserRecoveryCode, UUID> {

	List<UserRecoveryCode> findByUserIdAndUsedAtIsNull(UUID userId);

	long countByUserIdAndUsedAtIsNull(UUID userId);

	void deleteByUserId(UUID userId);
}
