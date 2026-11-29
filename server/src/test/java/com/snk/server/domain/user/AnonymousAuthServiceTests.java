package com.snk.server.domain.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import com.snk.server.infrastructure.persistence.user.RecoveryAccountData;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import static org.mockito.Mockito.when;

import com.snk.server.infrastructure.persistence.user.UserEntity;
import com.snk.server.infrastructure.persistence.user.UserRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AnonymousAuthServiceTests {

	@Mock
	private UserRepository userRepository;

	@Mock
	private RecoveryAccountData recoveryAccountData;

	@InjectMocks
	private AnonymousAuthService anonymousAuthService;

	@Test
	void shouldCreateAnonymousUserWhenInstallationIdIsNew() {
		when(userRepository.findByAuthProviderAndAnonymousInstallationId("anonymous", "install-1"))
			.thenReturn(Optional.empty());
		when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> {
			UserEntity entity = invocation.getArgument(0);
			entity.setCreatedAt(OffsetDateTime.now());
			entity.setUpdatedAt(OffsetDateTime.now());
			entity.setLastSeenAt(OffsetDateTime.now());
			return entity;
		});

		AnonymousUserResult result = anonymousAuthService.initializeAnonymousUser("install-1");

		ArgumentCaptor<UserEntity> captor = ArgumentCaptor.forClass(UserEntity.class);
		verify(userRepository).save(captor.capture());
		UserEntity saved = captor.getValue();
		assertThat(saved.getAuthProvider()).isEqualTo("anonymous");
		assertThat(saved.getStatus()).isEqualTo("active");
		assertThat(saved.getAnonymousInstallationId()).isEqualTo("install-1");
		assertThat(result.newlyCreated()).isTrue();
		assertThat(result.installationId()).isEqualTo("install-1");
	}

	@Test
	void shouldReuseAnonymousUserWhenInstallationIdExists() {
		UserEntity existing = new UserEntity();
		existing.setAuthProvider("anonymous");
		existing.setStatus("active");
		existing.setAnonymousInstallationId("install-2");
		existing.setCreatedAt(OffsetDateTime.now().minusDays(1));
		existing.setUpdatedAt(OffsetDateTime.now().minusDays(1));
		existing.setLastSeenAt(OffsetDateTime.now().minusDays(1));

		when(userRepository.findByAuthProviderAndAnonymousInstallationId("anonymous", "install-2"))
			.thenReturn(Optional.of(existing));
		when(userRepository.save(existing)).thenReturn(existing);

		AnonymousUserResult result = anonymousAuthService.initializeAnonymousUser("install-2");

		verify(userRepository).save(existing);
		assertThat(result.newlyCreated()).isFalse();
		assertThat(result.installationId()).isEqualTo("install-2");
		assertThat(result.authProvider()).isEqualTo("anonymous");
	}

	@Test
	void missingOrMismatchedDeviceCannotIssueCodes() {
		for (String authorization : new String[] {null, "", "Basic abc", "Bearer ", "Bearer detached-7-0", "Bearer other-device"}) {
			assertThatThrownBy(() -> anonymousAuthService.getOrCreateRecoveryCode(15L, authorization))
				.isInstanceOfSatisfying(ResponseStatusException.class, error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
		}
		verify(userRepository, never()).save(any());
	}

	@Test
	void refusesToDetachAnAccountWithDataAndCanReplaceAnEmptyAccount() {
		UserEntity source = new UserEntity();
		source.setStatus("active");
		source.setAnonymousInstallationId("previous");
		source.setRecoveryCode("ABCD-EFGH");
		UserEntity destination = new UserEntity();
		ReflectionTestUtils.setField(destination, "id", 27L);
		destination.setStatus("active");
		destination.setAnonymousInstallationId("destination");
		when(userRepository.lockRecoveryAccounts("ABCD-EFGH", "destination")).thenReturn(List.of(source, destination));
		when(recoveryAccountData.hasData(27L)).thenReturn(true, false);

		assertThatThrownBy(() -> anonymousAuthService.recoverByCode("ABCD-EFGH", "destination"))
			.isInstanceOfSatisfying(ResponseStatusException.class, error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
		assertThat(source.getAnonymousInstallationId()).isEqualTo("previous");
		assertThat(destination.getAnonymousInstallationId()).isEqualTo("destination");
		verify(userRepository, never()).saveAndFlush(any());

		when(userRepository.save(source)).thenReturn(source);
		anonymousAuthService.recoverByCode("ABCD-EFGH", "destination");
		assertThat(source.getAnonymousInstallationId()).isEqualTo("destination");
		assertThat(destination.getAnonymousInstallationId()).isNull();
	}

	@Test
	void shouldGenerateRecoveryCodeAndRecoverAccount() {
		UserEntity existing = new UserEntity();
		existing.setAuthProvider("anonymous");
		existing.setStatus("active");
		existing.setAnonymousInstallationId("old-phone");
		existing.setCreatedAt(OffsetDateTime.now().minusDays(2));
		existing.setUpdatedAt(OffsetDateTime.now().minusDays(2));
		existing.setLastSeenAt(OffsetDateTime.now().minusDays(2));

		when(userRepository.lockActiveAnonymousOwner(15L, "old-phone")).thenReturn(Optional.of(existing));
		when(userRepository.findByRecoveryCode(any())).thenReturn(Optional.empty());
		when(userRepository.save(existing)).thenReturn(existing);

		String code = anonymousAuthService.getOrCreateRecoveryCode(15L, "Bearer old-phone");
		assertThat(code).matches("[2-9A-HJ-NP-Z]{4}-[2-9A-HJ-NP-Z]{4}");

		when(userRepository.lockRecoveryAccounts(code, "new-phone")).thenReturn(List.of(existing));

		AnonymousUserResult recovered = anonymousAuthService.recoverByCode(code.replace("-", "").toLowerCase(), "new-phone");
		assertThat(recovered.installationId()).isEqualTo("new-phone");
		assertThat(anonymousAuthService.recoverByCode(code, "new-phone").installationId()).isEqualTo("new-phone");
	}
}
