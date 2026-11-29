package com.snk.server.domain.user;

import com.snk.server.infrastructure.persistence.user.UserEntity;
import com.snk.server.infrastructure.persistence.user.UserRepository;
import com.snk.server.infrastructure.persistence.user.RecoveryAccountData;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AnonymousAuthService {

	private static final char[] CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
	private static final SecureRandom RANDOM = new SecureRandom();

	private final UserRepository userRepository;

	private final RecoveryAccountData recoveryAccountData;

	public AnonymousAuthService(UserRepository userRepository, RecoveryAccountData recoveryAccountData) {
		this.recoveryAccountData = recoveryAccountData;
		this.userRepository = userRepository;
	}

	@Transactional
	public AnonymousUserResult initializeAnonymousUser(String installationId) {
		return userRepository
			.findByAuthProviderAndAnonymousInstallationId(AuthProvider.ANONYMOUS.getValue(), installationId)
			.map(existingUser -> {
				existingUser.setLastSeenAt(OffsetDateTime.now());
				UserEntity savedUser = userRepository.save(existingUser);
				return toResult(savedUser, false);
			})
			.orElseGet(() -> {
				UserEntity user = new UserEntity();
				user.setAuthProvider(AuthProvider.ANONYMOUS.getValue());
				user.setStatus(UserStatus.ACTIVE.getValue());
				user.setAnonymousInstallationId(installationId);
				UserEntity savedUser = userRepository.save(user);
				return toResult(savedUser, true);
			});
	}

	@Transactional
	public String getOrCreateRecoveryCode(Long userId, String authorization) {
		UserEntity user = AnonymousDevice.requireOwner(userRepository, userId, authorization);
		if (user.getRecoveryCode() != null && !user.getRecoveryCode().isBlank()) {
			return user.getRecoveryCode();
		}
		for (int attempt = 0; attempt < 10; attempt++) {
			String candidate = generateRecoveryCode();
			if (userRepository.findByRecoveryCode(candidate).isEmpty()) {
				user.setRecoveryCode(candidate);
				userRepository.save(user);
				return candidate;
			}
		}
		throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to allocate recovery code.");
	}

	@Transactional
	public AnonymousUserResult recoverByCode(String rawRecoveryCode, String rawInstallationId) {
		String normalizedCode = normalizeRecoveryCode(rawRecoveryCode);
		String installationId = rawInstallationId == null ? "" : rawInstallationId.trim();
		if (normalizedCode == null || installationId.isBlank() || installationId.startsWith("detached-")) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid recoveryCode and installationId are required.");
		}
		var accounts = userRepository.lockRecoveryAccounts(normalizedCode, installationId);
		UserEntity targetUser = accounts.stream()
			.filter(user -> normalizedCode.equals(user.getRecoveryCode()) && UserStatus.ACTIVE.getValue().equals(user.getStatus()))
			.findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recovery code not found."));
		if (installationId.equals(targetUser.getAnonymousInstallationId())) {
			return toResult(targetUser, false);
		}
		for (UserEntity existing : accounts) {
			if (installationId.equals(existing.getAnonymousInstallationId())) {
				if (!UserStatus.ACTIVE.getValue().equals(existing.getStatus()) || recoveryAccountData.hasData(existing.getId())) {
					throw new ResponseStatusException(HttpStatus.CONFLICT, "This device already has account data.");
				}
				existing.setAnonymousInstallationId(null);
				userRepository.saveAndFlush(existing);
			}
		}

		targetUser.setAnonymousInstallationId(installationId);
		targetUser.setLastSeenAt(OffsetDateTime.now());
		UserEntity saved = userRepository.save(targetUser);
		return toResult(saved, false);
	}

	private String generateRecoveryCode() {
		StringBuilder sb = new StringBuilder(9);
		for (int i = 0; i < 8; i++) {
			if (i == 4) {
				sb.append('-');
			}
			sb.append(CODE_ALPHABET[RANDOM.nextInt(CODE_ALPHABET.length)]);
		}
		return sb.toString();
	}

	private String normalizeRecoveryCode(String raw) {
		if (raw == null) {
			return null;
		}
		String stripped = raw.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
		if (stripped.length() != 8) {
			return null;
		}
		return stripped.substring(0, 4) + "-" + stripped.substring(4);
	}

	private AnonymousUserResult toResult(UserEntity user, boolean newlyCreated) {
		return new AnonymousUserResult(
			user.getId(),
			user.getAuthProvider(),
			user.getAnonymousInstallationId(),
			newlyCreated,
			user.getCreatedAt(),
			user.getLastSeenAt()
		);
	}
}
