package com.snk.server.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RecoverAccountRequest(
	@NotBlank(message = "recoveryCode is required")
	@Size(max = 32, message = "recoveryCode is too long")
	String recoveryCode,
	@NotBlank(message = "installationId is required")
	@Size(max = 128, message = "installationId is too long")
	String installationId
) {
}
