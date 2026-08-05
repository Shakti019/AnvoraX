package com.anvorax.config;

import com.anvorax.post.entity.Post;
import com.anvorax.post.repository.PostRepository;
import com.anvorax.security.RoleName;
import com.anvorax.shorts.entity.Short;
import com.anvorax.shorts.repository.ShortRepository;
import com.anvorax.user.entity.Role;
import com.anvorax.user.entity.User;
import com.anvorax.user.repository.RoleRepository;
import com.anvorax.user.repository.UserRepository;
import com.anvorax.video.entity.Video;
import com.anvorax.video.repository.VideoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DemoDataSeederTest {

	@Mock
	private UserRepository userRepository;

	@Mock
	private RoleRepository roleRepository;

	@Mock
	private VideoRepository videoRepository;

	@Mock
	private ShortRepository shortRepository;

	@Mock
	private PostRepository postRepository;

	@Mock
	private PasswordEncoder passwordEncoder;

	@InjectMocks
	private DemoDataSeeder demoDataSeeder;

	@Test
	void seedCreatesRequestedUsersAndContentWhenStoreIsEmpty() {
		when(userRepository.count()).thenReturn(0L);
		when(videoRepository.count()).thenReturn(0L);
		when(shortRepository.count()).thenReturn(0L);
		when(postRepository.count()).thenReturn(0L);
		when(roleRepository.findByName(RoleName.ROLE_USER)).thenReturn(Optional.of(new Role(RoleName.ROLE_USER)));
		when(passwordEncoder.encode(org.mockito.ArgumentMatchers.anyString())).thenReturn("encoded-password");
		when(userRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
		when(videoRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
		when(shortRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
		when(postRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

		DemoDataSeeder.SeedSummary summary = demoDataSeeder.seedDemoData();

		assertThat(summary.users()).isEqualTo(20);
		assertThat(summary.videos()).isEqualTo(100);
		assertThat(summary.shorts()).isEqualTo(100);
		assertThat(summary.posts()).isEqualTo(100);

		verify(userRepository).saveAll(org.mockito.ArgumentMatchers.argThat((List<User> users) -> users.size() == 20));
		verify(videoRepository).saveAll(org.mockito.ArgumentMatchers.argThat((List<Video> videos) -> videos.size() == 100));
		verify(shortRepository).saveAll(org.mockito.ArgumentMatchers.argThat((List<Short> shorts) -> shorts.size() == 100));
		verify(postRepository).saveAll(org.mockito.ArgumentMatchers.argThat((List<Post> posts) -> posts.size() == 100));
	}
}
