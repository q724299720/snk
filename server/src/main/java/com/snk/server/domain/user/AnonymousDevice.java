package com.snk.server.domain.user;

import com.snk.server.infrastructure.persistence.user.UserEntity;
import com.snk.server.infrastructure.persistence.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class AnonymousDevice {

	private AnonymousDevice() {}

	public static UserEntity requireOwner(UserRepository users, Long userId, String authorization) {
		if (userId == null || authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
			throw unauthorized();
		}
		String installation = authorization.substring(7);
		if (installation.isBlank() || installation.length() > 128 || installation.startsWith("detached-")
			|| installation.chars().anyMatch(Character::isWhitespace)) {
			throw unauthorized();
		}
		return users.lockActiveAnonymousOwner(userId, installation).orElseThrow(AnonymousDevice::unauthorized);
	}

	private static ResponseStatusException unauthorized() {
		return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Device authentication required.");
	}
}
