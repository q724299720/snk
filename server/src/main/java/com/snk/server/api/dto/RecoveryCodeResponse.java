package com.snk.server.api.dto;

public record RecoveryCodeResponse(
	Long userId,
	String recoveryCode
) {
}
