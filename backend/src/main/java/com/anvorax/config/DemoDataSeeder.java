package com.anvorax.config;

import com.anvorax.common.model.Author;
import com.anvorax.common.model.MediaItem;
import com.anvorax.common.model.Visibility;
import com.anvorax.identity.model.IdentityMode;
import com.anvorax.post.entity.Post;
import com.anvorax.post.repository.PostRepository;
import com.anvorax.security.RoleName;
import com.anvorax.shorts.entity.Short;
import com.anvorax.shorts.repository.ShortRepository;
import com.anvorax.user.entity.Role;
import com.anvorax.user.entity.User;
import com.anvorax.user.entity.UserStatus;
import com.anvorax.user.repository.RoleRepository;
import com.anvorax.user.repository.UserRepository;
import com.anvorax.video.entity.Video;
import com.anvorax.video.repository.VideoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;

/**
 * Legacy in-process demo seeder, off unless {@code anvorax.seed.demo=true}.
 *
 * <p>It is superseded by {@code seed/seed.mjs}, which drives the public API the
 * way a real client does, so uploads, counters, notifications and celebrity
 * signals all happen through the code paths they normally would. This class
 * wrote entities straight to the repositories, which let it produce states the
 * API cannot: video rows whose thumbnail key pointed at the video file, and
 * author snapshots referencing users that a restart had already discarded.
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "anvorax.seed.demo", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

	private static final int USER_COUNT = 20;
	private static final int VIDEO_COUNT = 100;
	private static final int SHORT_COUNT = 100;
	private static final int POST_COUNT = 100;

	private static final DateTimeFormatter DATE_PREFIX = DateTimeFormatter.ofPattern("yyyy/MM/dd");

	private final UserRepository userRepository;
	private final RoleRepository roleRepository;
	private final VideoRepository videoRepository;
	private final ShortRepository shortRepository;
	private final PostRepository postRepository;
	private final PasswordEncoder passwordEncoder;

	@Value("${anvorax.import.seed-dir:storage_seed}")
	private String seedDir;

	@Value("${anvorax.storage.local.root:./storage}")
	private String storageRoot;

	@Value("${anvorax.storage.public-base-url:http://localhost:8080/media}")
	private String publicBaseUrl;

	private final Random random = new Random();

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		SeedSummary summary = seedDemoData();
		if (summary.users() > 0) {
			log.info("Seeded {} users, {} videos, {} shorts, {} posts", summary.users(), summary.videos(),
					summary.shorts(), summary.posts());
		}
	}

	@Transactional
	public SeedSummary seedDemoData() {
		if (userRepository.count() > 0 || videoRepository.count() > 0 || shortRepository.count() > 0
				|| postRepository.count() > 0) {
			return new SeedSummary(0, 0, 0, 0);
		}

		Role roleUser = roleRepository.findByName(RoleName.ROLE_USER)
				.orElseGet(() -> roleRepository.save(new Role(RoleName.ROLE_USER)));
		Role roleCreator = roleRepository.findByName(RoleName.ROLE_CREATOR)
				.orElseGet(() -> roleRepository.save(new Role(RoleName.ROLE_CREATOR)));
		Role roleModerator = roleRepository.findByName(RoleName.ROLE_MODERATOR)
				.orElseGet(() -> roleRepository.save(new Role(RoleName.ROLE_MODERATOR)));

		List<User> users = new ArrayList<>(USER_COUNT);
		for (int i = 0; i < USER_COUNT; i++) {
			String username = "creator" + (i + 1);
			User user = User.builder()
					.email(username + "@demo.local")
					.username(username)
					.passwordHash(passwordEncoder.encode("demo1234"))
					.displayName("Demo " + (i + 1))
					.avatarUrl("https://images.unsplash.com/photo-" + (i + 1) + "?auto=format&fit=crop&w=200&q=80")
					.bio("Warm-start creator " + (i + 1) + " sharing daily demos")
					.emailVerified(true)
					.status(UserStatus.ACTIVE)
					.build();
			user.addRole(roleUser);
			if (i % 4 == 0) {
				user.addRole(roleCreator);
			}
			if (i % 10 == 0) {
				user.addRole(roleModerator);
			}
			// assign a stable id so author snapshots can reference it immediately
			user.setId(UUID.randomUUID());
			users.add(user);
		}
		users = userRepository.saveAll(users);

		// try to find seed files under the configured seed directory
		List<Path> seedVideos = listSeedFiles("videos");
		List<Video> videos = new ArrayList<>(VIDEO_COUNT);
		for (int i = 0; i < VIDEO_COUNT; i++) {
		    User author = users.get(i % users.size());
		    String title = pickTitle(i, "video");
		    String description = "Warm-start long-form video " + (i + 1) + " for the demo feed.";
		    List<String> tags = List.of("demo", "video", "seed" + (i % 5));
		    String videoKey = "demo/video/" + (i + 1) + ".mp4";
		    String thumbKey = "demo/thumb/" + (i + 1) + ".jpg";
		    if (!seedVideos.isEmpty() && i < seedVideos.size()) {
		        try {
		            videoKey = storeSeedFile(seedVideos.get(i), "video");
		            // try to locate a thumbnail in the seed thumbs folder next to videos
		            thumbKey = storeSeedFile(seedVideos.get(i), "thumb");
		        } catch (Exception ex) {
		            log.warn("Failed importing seed video {}", seedVideos.get(i), ex);
		        }
		    }
		    videos.add(Video.builder()
			    .author(Author.builder()
				    .actorId(author.getId().toString())
						.mode(IdentityMode.PUBLIC)
						.handle(author.getUsername())
						.displayName(author.getDisplayName())
						.avatarUrl(author.getAvatarUrl())
						.build())
						.title(title)
						.description(description)
						.tags(tags)
						.keywords(List.of("demo", "warmstart", "video"))
						.category(i % 3 == 0 ? "Technology" : i % 3 == 1 ? "Lifestyle" : "Education")
						.videoKey(videoKey)
						.thumbnailKey(thumbKey)
						.duration(90 + (i % 60))
						.sizeBytes(2_000_000L + i)
						.visibility(Visibility.PUBLIC)
						.viewCount(250 + i * 3L + random.nextInt(200))
						.likeCount(20 + i + random.nextInt(50))
						.commentCount(5 + (i % 10) + random.nextInt(10))
						.bookmarkCount(2 + (i % 4) + random.nextInt(3))
						.shareCount(1 + (i % 3) + random.nextInt(3))
						.watchTimeSeconds(5000 + i * 17L + random.nextInt(3000))
						.build());
		}
		videos = videoRepository.saveAll(videos);

		List<Path> seedShorts = listSeedFiles("shorts");
		List<Short> shorts = new ArrayList<>(SHORT_COUNT);
		for (int i = 0; i < SHORT_COUNT; i++) {
		    User author = users.get(i % users.size());
		    String caption = "Seeded short " + (i + 1) + " from " + author.getDisplayName();
		    String videoKey = "demo/short/" + (i + 1) + ".mp4";
		    String thumbKey = "demo/short-thumb/" + (i + 1) + ".jpg";
		    if (!seedShorts.isEmpty() && i < seedShorts.size()) {
		        try {
		            videoKey = storeSeedFile(seedShorts.get(i), "short");
		            thumbKey = storeSeedFile(seedShorts.get(i), "short-thumb");
		        } catch (Exception ex) {
		            log.warn("Failed importing seed short {}", seedShorts.get(i), ex);
		        }
		    }
		    shorts.add(Short.builder()
			    .author(Author.builder()
				    .actorId(author.getId().toString())
						.mode(IdentityMode.PUBLIC)
						.handle(author.getUsername())
						.displayName(author.getDisplayName())
						.avatarUrl(author.getAvatarUrl())
						.build())
						.caption(caption)
						.videoKey(videoKey)
						.thumbnailKey(thumbKey)
						.duration(20 + (i % 30))
						.sizeBytes(900_000L + i)
						.hashtags(List.of("#demo", "#shorts", "#seed" + (i % 7)))
						.mentions(List.of("@" + author.getUsername()))
						.keywords(List.of("demo", "short", "warmstart"))
						.soundId("sound-" + ((i % 12) + 1))
						.soundName("Demo sound " + ((i % 12) + 1))
						.visibility(Visibility.PUBLIC)
						.viewCount(120 + i * 4L + random.nextInt(150))
						.likeCount(15 + i + random.nextInt(30))
						.commentCount(3 + (i % 6) + random.nextInt(6))
						.bookmarkCount(1 + (i % 3) + random.nextInt(2))
						.shareCount(1 + (i % 4) + random.nextInt(3))
						.engagementScore(1000 + i + random.nextInt(200))
						.build());
		}
		shorts = shortRepository.saveAll(shorts);

		List<Post> posts = new ArrayList<>(POST_COUNT);
		List<Path> seedImages = listSeedFiles("images");
		for (int i = 0; i < POST_COUNT; i++) {
			User author = users.get(i % users.size());
			String label = i % 2 == 0 ? "Picture post" : "Text post";
			List<MediaItem> media = new ArrayList<>();
			if (i % 3 != 0) {
				Path image = null;
				if (!seedImages.isEmpty() && i < seedImages.size()) {
					image = seedImages.get(i);
				}
				String key = "demo/media/" + (i + 1) + ".jpg";
				String url = publicBaseUrl + "/" + key;
				if (image != null) {
					try {
						key = storeSeedFile(image, "media");
						url = publicBaseUrl + "/" + key;
					} catch (Exception ex) {
						log.warn("Failed importing seed image {}", image, ex);
					}
				}
				media.add(MediaItem.builder()
						.key(key)
						.url(url)
						.kind(MediaItem.Kind.IMAGE)
						.mimeType("image/jpeg")
						.sizeBytes(150_000L + i)
						.width(1080)
						.height(720)
						.build());
			}
			    posts.add(Post.builder()
				    .author(Author.builder()
					    .actorId(author.getId().toString())
							.mode(IdentityMode.PUBLIC)
							.handle(author.getUsername())
							.displayName(author.getDisplayName())
							.avatarUrl(author.getAvatarUrl())
							.build())
					.title(i % 4 == 0 ? "Seeded " + label + " " + (i + 1) : null)
					.text("Warm-start post " + (i + 1) + " from the demo network. " + label)
					.media(media)
					.hashtags(List.of("#demo", "#seed", "#post" + (i % 5)))
					.mentions(List.of("@" + author.getUsername()))
					.keywords(List.of("demo", "warmstart", "post"))
					.visibility(Visibility.PUBLIC)
					.likeCount(12 + i)
					.commentCount(4 + (i % 7))
					.replyCount(1 + (i % 3))
					.repostCount(i % 5 == 0 ? 1 : 0)
					.viewCount(200 + i * 2L)
					.bookmarkCount(1 + (i % 3))
					.shareCount(1 + (i % 2))
					.build());
		}
		posts = postRepository.saveAll(posts);

		return new SeedSummary(users.size(), videos.size(), shorts.size(), posts.size());
	}

		private List<Path> listSeedFiles(String subdir) {
			// No configured seed directory simply means there is nothing to import;
			// it must not abort seeding with a NullPointerException.
			if (seedDir == null || seedDir.isBlank()) {
				return List.of();
			}
			Path dir = Path.of(seedDir).resolve(subdir);
			if (!Files.exists(dir) || !Files.isDirectory(dir)) {
				return List.of();
			}
			try (Stream<Path> stream = Files.list(dir)) {
				return stream.filter(Files::isRegularFile).sorted().collect(Collectors.toList());
			} catch (IOException e) {
				log.warn("Could not list seed files in {}", dir, e);
				return List.of();
			}
		}

		private String storeSeedFile(Path source, String folder) throws IOException {
			String filename = source.getFileName().toString();
			int dot = filename.lastIndexOf('.');
			String ext = dot == -1 ? "" : filename.substring(dot + 1);
			String cleaned = folder == null ? "misc" : folder.replaceAll("[^a-zA-Z0-9-_]", "");
			if (cleaned.isBlank()) cleaned = "misc";
			String key = String.format("%s/%s/%s%s", cleaned,
				LocalDate.now().format(DATE_PREFIX), UUID.randomUUID().toString().replace("-", ""),
				ext.isEmpty() ? "" : "." + ext);
			Path destRoot = Path.of(storageRoot).toAbsolutePath().normalize();
			Path dest = destRoot.resolve(key);
			Files.createDirectories(dest.getParent());
			Files.copy(source, dest, StandardCopyOption.REPLACE_EXISTING);
			return key;
		}

		private String pickTitle(int i, String kind) {
			String[] adjectives = {"Quick","Amazing","Interesting","Cute","Short","Deep","Surprising","Behind-the-scenes","Top"};
			String[] nouns = {"Trick","Review","Clip","Guide","Moment","Insight","Demo","Highlight","Showcase"};
			String a = adjectives[i % adjectives.length];
			String n = nouns[i % nouns.length];
			return a + " " + n + " " + (i + 1);
		}

	record SeedSummary(int users, int videos, int shorts, int posts) {
	}
}
