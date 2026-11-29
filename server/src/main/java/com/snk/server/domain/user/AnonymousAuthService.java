package com.snk.server.domain.user;

import com.snk.server.infrastructure.persistence.user.UserEntity;
import com.snk.server.infrastructure.persistence.user.UserRepository;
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

	public AnonymousAuthService(UserRepository userRepository) {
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
	public String getOrCreateRecoveryCode(Long userId) {
		UserEntity user = userRepository.findById(userId)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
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
		if (normalizedCode == null || installationId.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid recoveryCode and installationId are required.");
		}
		UserEntity targetUser = userRepository.findByRecoveryCode(normalizedCode)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recovery code not found."));

		// Detach any other anonymous account currently linked to this device's installationId
		userRepository
			.findByAuthProviderAndAnonymousInstallationId(AuthProvider.ANONYMOUS.getValue(), installationId)
			.filter(existing -> !existing.getId().equals(targetUser.getId()))
			.ifPresent(existing -> {
				existing.setAnonymousInstallationId("detached-" + existing.getId() + "-" + System.currentTimeMillis());
				userRepository.saveAndFlush(existing);
			});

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
