package com.snk.server.infrastructure.persistence.user;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<UserEntity, Long> {

	@Query(value = "SELECT * FROM users WHERE auth_provider = :authProvider AND anonymous_installation_id = :anonymousInstallationId FOR UPDATE", nativeQuery = true)
	Optional<UserEntity> findByAuthProviderAndAnonymousInstallationId(String authProvider, String anonymousInstallationId);

	Optional<UserEntity> findByRecoveryCode(String recoveryCode);

	@Query(value = """
		SELECT * FROM users WHERE id = :userId AND anonymous_installation_id = :installationId
			AND auth_provider = 'anonymous' AND status = 'active' FOR UPDATE
		""", nativeQuery = true)
	Optional<UserEntity> lockActiveAnonymousOwner(Long userId, String installationId);

	@Query(value = """
		SELECT * FROM users WHERE auth_provider = 'anonymous'
			AND (recovery_code = :code OR anonymous_installation_id = :installationId)
		ORDER BY id FOR UPDATE
		""", nativeQuery = true)
	List<UserEntity> lockRecoveryAccounts(String code, String installationId);
}
