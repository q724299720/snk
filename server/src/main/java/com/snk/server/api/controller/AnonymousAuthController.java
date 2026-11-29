package com.snk.server.api.controller;

import com.snk.server.api.dto.AnonymousAuthRequest;
import com.snk.server.api.dto.AnonymousAuthResponse;
import com.snk.server.api.dto.RecoverAccountRequest;
import com.snk.server.api.dto.RecoveryCodeRequest;
import com.snk.server.api.dto.RecoveryCodeResponse;
import com.snk.server.domain.user.AnonymousAuthService;
import com.snk.server.domain.user.AnonymousUserResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AnonymousAuthController {

	private final AnonymousAuthService anonymousAuthService;

	public AnonymousAuthController(AnonymousAuthService anonymousAuthService) {
		this.anonymousAuthService = anonymousAuthService;
	}

	@PostMapping("/anonymous")
	public AnonymousAuthResponse initializeAnonymousUser(@Valid @RequestBody AnonymousAuthRequest request) {
		AnonymousUserResult result = anonymousAuthService.initializeAnonymousUser(request.installationId());
		return toAuthResponse(result);
	}

	@PostMapping("/recovery-code")
	public RecoveryCodeResponse getOrCreateRecoveryCode(
		@Valid @RequestBody RecoveryCodeRequest request,
		@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization
	) {
		String code = anonymousAuthService.getOrCreateRecoveryCode(request.userId(), authorization);
		return new RecoveryCodeResponse(request.userId(), code);
	}

	@PostMapping("/recover")
	public AnonymousAuthResponse recoverByCode(@Valid @RequestBody RecoverAccountRequest request) {
		AnonymousUserResult result = anonymousAuthService.recoverByCode(request.recoveryCode(), request.installationId());
		return toAuthResponse(result);
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	public ProblemDetail concurrentAccountChange() {
		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Account state changed. Retry the request.");
	}

	private AnonymousAuthResponse toAuthResponse(AnonymousUserResult result) {
		return new AnonymousAuthResponse(
			result.userId(),
			result.authProvider(),
			result.installationId(),
			result.newlyCreated(),
			result.createdAt(),
			result.lastSeenAt()
		);
	}
}
