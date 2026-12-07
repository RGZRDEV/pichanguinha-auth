package com.rigozdev.pichanguinha_auth.repository;

import com.rigozdev.pichanguinha_auth.entity.UserAccount;
import com.rigozdev.pichanguinha_auth.entity.UserRole;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

	Optional<UserAccount> findByEmailIgnoreCase(String email);

	Optional<UserAccount> findByUsernameIgnoreCase(String username);

	boolean existsByEmailIgnoreCase(String email);

	boolean existsByUsernameIgnoreCase(String username);

	long countByRoleAndEnabledTrue(UserRole role);

	@Query("""
			SELECT u FROM UserAccount u
			WHERE (:q IS NULL OR :q = ''
				OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%'))
				OR LOWER(u.username) LIKE LOWER(CONCAT('%', :q, '%'))
				OR LOWER(u.displayName) LIKE LOWER(CONCAT('%', :q, '%')))
			""")
	Page<UserAccount> searchUsers(@Param("q") String query, Pageable pageable);
}
