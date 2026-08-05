package com.anvorax.config;

import com.anvorax.common.model.Author;
import com.anvorax.common.model.MediaItem;
import com.anvorax.common.model.Visibility;
import com.anvorax.identity.model.IdentityMode;
import com.anvorax.post.entity.Post;
import com.anvorax.post.repository.PostRepository;
import com.anvorax.shorts.entity.Short;
import com.anvorax.shorts.repository.ShortRepository;
import com.anvorax.user.entity.Role;
import com.anvorax.user.entity.User;
import com.anvorax.user.entity.UserStatus;
import com.anvorax.user.repository.RoleRepository;
import com.anvorax.user.repository.UserRepository;
import com.anvorax.video.entity.Video;
import com.anvorax.video.repository.VideoRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Imports collected media files into the local storage root and creates DB
 * documents referencing them. Enabled with `-Danvorax.import.media=true`.
 */
@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "anvorax.import.media", havingValue = "true")
public class StorageMediaImporter implements ApplicationRunner {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final VideoRepository videoRepository;
    private final ShortRepository shortRepository;
    private final PostRepository postRepository;
    private final ObjectMapper objectMapper;

    @Value("${anvorax.import.manifest:storage_seed/manifest.json}")
    private String manifestPath;

    @Value("${anvorax.storage.local.root:./storage}")
    private String storageRoot;

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        log.info("StorageMediaImporter: import enabled, manifest={} storageRoot={}", manifestPath, storageRoot);
        Path manifest = Path.of(manifestPath);
        if (!Files.exists(manifest)) {
            log.warn("Manifest {} not found — skipping import", manifest);
            return;
        }

        List<Map<String, Object>> entries;
        try {
            entries = objectMapper.readValue(manifest.toFile(), new TypeReference<>() {});
        } catch (IOException ex) {
            log.error("Could not read manifest: {}", ex.getMessage());
            return;
        }

        // ensure roles
        Role roleUser = roleRepository.findByName(com.anvorax.security.RoleName.ROLE_USER)
                .orElseGet(() -> roleRepository.save(new Role(com.anvorax.security.RoleName.ROLE_USER)));

        // create demo users
        List<User> users = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            String username = "demo_user" + (i + 1);
            User u = User.builder()
                    .email(username + "@demo.local")
                    .username(username)
                    .passwordHash("seeded")
                    .displayName("Demo User " + (i + 1))
                    .avatarUrl(null)
                    .bio("Auto-imported demo user " + (i + 1))
                    .emailVerified(true)
                    .status(UserStatus.ACTIVE)
                    .build();
            u.setId(UUID.randomUUID());
            u.addRole(roleUser);
            users.add(u);
        }
        users = userRepository.saveAll(users);

        Path root = Path.of(storageRoot).toAbsolutePath().normalize();
        Files.createDirectories(root);

        List<Video> videos = new ArrayList<>();
        List<Short> shorts = new ArrayList<>();
        List<Post> posts = new ArrayList<>();

        int vCount = 0, sCount = 0, pCount = 0;
        for (int i = 0; i < entries.size(); i++) {
            Map<String, Object> e = entries.get(i);
            String kind = (String) e.get("kind");
            String file = (String) e.get("file");
            Path src = Path.of(file);
            if (!Files.exists(src)) continue;

            String filename = src.getFileName().toString();
            String key = "demo/" + kind + "/" + UUID.randomUUID() + "-" + filename;
            Path dest = root.resolve(key);
            Files.createDirectories(dest.getParent());
            Files.copy(src, dest, StandardCopyOption.REPLACE_EXISTING);

            User author = users.get((i) % users.size());
            Author a = Author.builder()
                    .actorId(author.getId().toString())
                    .mode(IdentityMode.PUBLIC)
                    .handle(author.getUsername())
                    .displayName(author.getDisplayName())
                    .avatarUrl(author.getAvatarUrl())
                    .build();

            if ("video".equals(kind)) {
                vCount++;
                Video vid = Video.builder()
                        .author(a)
                        .title("Demo video " + vCount)
                        .description("Imported demo video")
                        .videoKey(key)
                        .thumbnailKey(null)
                        .duration(60)
                        .sizeBytes(((Number) e.getOrDefault("size", 0)).longValue())
                        .visibility(Visibility.PUBLIC)
                        .viewCount(100 + vCount)
                        .likeCount(10 + vCount)
                        .commentCount(2 + (vCount % 5))
                        .bookmarkCount(1 + (vCount % 3))
                        .shareCount(1 + (vCount % 4))
                        .build();
                videos.add(vid);
            } else if ("short".equals(kind)) {
                sCount++;
                Short sh = Short.builder()
                        .author(a)
                        .caption("Demo short " + sCount + " #demo #shorts")
                        .videoKey(key)
                        .thumbnailKey(null)
                        .duration(15)
                        .sizeBytes(((Number) e.getOrDefault("size", 0)).longValue())
                        .hashtags(List.of("demo", "shorts"))
                        .visibility(Visibility.PUBLIC)
                        .viewCount(50 + sCount)
                        .likeCount(5 + sCount)
                        .commentCount(1 + (sCount % 3))
                        .engagementScore(500 + sCount)
                        .build();
                shorts.add(sh);
            } else if ("image".equals(kind)) {
                pCount++;
                MediaItem m = MediaItem.builder().key(key).url(null).kind(MediaItem.Kind.IMAGE).mimeType("image/jpeg").sizeBytes(((Number) e.getOrDefault("size", 0)).longValue()).build();
                Post post = Post.builder()
                        .author(a)
                        .title(null)
                        .text("Imported image post " + pCount + " #demo #image")
                        .media(List.of(m))
                        .hashtags(List.of("demo", "image"))
                        .visibility(Visibility.PUBLIC)
                        .likeCount(8 + pCount)
                        .commentCount(1 + (pCount % 4))
                        .viewCount(30 + pCount)
                        .build();
                posts.add(post);
            }
        }

        if (!videos.isEmpty()) videoRepository.saveAll(videos);
        if (!shorts.isEmpty()) shortRepository.saveAll(shorts);
        if (!posts.isEmpty()) postRepository.saveAll(posts);

        log.info("Imported {} videos, {} shorts, {} posts and {} users", vCount, sCount, pCount, users.size());
    }
}
