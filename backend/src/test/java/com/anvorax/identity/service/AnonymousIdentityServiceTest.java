package com.anvorax.identity.service;

import com.anvorax.common.service.AuditService;
import com.anvorax.identity.entity.AnonymousIdentity;
import com.anvorax.identity.repository.AnonymousIdentityRepository;
import com.anvorax.user.entity.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AnonymousIdentityServiceTest {

	@Mock
	private AnonymousIdentityRepository repository;

	@Mock
	private HandleGenerator handleGenerator;

	@Mock
	private AuditService auditService;

	@InjectMocks
	private AnonymousIdentityService service;

	private User userWithId(UUID id) {
		User user = new User();
		user.setId(id);
		user.setUsername("shakti");
		return user;
	}

	@Test
	void createsTheAliasOnFirstUseAndAuditsIt() {
		UUID userId = UUID.randomUUID();
		User user = userWithId(userId);
		given(repository.findByUserId(userId)).willReturn(Optional.empty());
		given(handleGenerator.generateUniqueHandle()).willReturn("shadow_fox_0421");
		given(handleGenerator.generateAvatarSeed()).willReturn("abcdef");
		given(repository.save(any(AnonymousIdentity.class))).willAnswer(invocation -> {
			AnonymousIdentity saved = invocation.getArgument(0);
			saved.setId(UUID.randomUUID());
			return saved;
		});

		AnonymousIdentity created = service.getOrCreateFor(user);

		assertThat(created.getHandle()).isEqualTo("shadow_fox_0421");
		assertThat(created.getUser()).isSameAs(user);
		assertThat(created.isActive()).isTrue();
		verify(auditService).record(eq(userId), eq("ANONYMOUS_IDENTITY_CREATED"), eq("AnonymousIdentity"),
				anyString(), eq(null));
	}

	@Test
	void reusesTheExistingAliasSoAPseudonymStaysStable() {
		UUID userId = UUID.randomUUID();
		AnonymousIdentity existing = AnonymousIdentity.builder().handle("quiet_raven_7788").build();
		given(repository.findByUserId(userId)).willReturn(Optional.of(existing));

		AnonymousIdentity result = service.getOrCreateFor(userWithId(userId));

		assertThat(result).isSameAs(existing);
		verify(repository, never()).save(any());
		verify(auditService, never()).record(any(), anyString(), anyString(), anyString(), any());
	}

	@Test
	void resolvingAnAliasBackToItsOwnerIsAlwaysAudited() {
		UUID anonymousId = UUID.randomUUID();
		UUID ownerId = UUID.randomUUID();
		UUID moderatorId = UUID.randomUUID();
		AnonymousIdentity identity = AnonymousIdentity.builder()
				.user(userWithId(ownerId))
				.handle("hollow_lynx_0002")
				.build();
		given(repository.findById(anonymousId)).willReturn(Optional.of(identity));

		UUID resolved = service.resolveToUserId(anonymousId, moderatorId, "abuse report #42");

		assertThat(resolved).isEqualTo(ownerId);
		ArgumentCaptor<String> detail = ArgumentCaptor.forClass(String.class);
		verify(auditService).record(eq(moderatorId), eq("ANONYMOUS_IDENTITY_RESOLVED"), eq("AnonymousIdentity"),
				eq(anonymousId.toString()), detail.capture());
		assertThat(detail.getValue()).isEqualTo("abuse report #42");
	}
}
