package com.anvorax.video.service;

import com.anvorax.common.dto.AuthorView;
import com.anvorax.common.dto.PageResponse;
import com.anvorax.common.exception.BusinessException;
import com.anvorax.common.exception.ResourceNotFoundException;
import com.anvorax.common.model.Author;
import com.anvorax.common.model.Visibility;
import com.anvorax.common.storage.StorageService;
import com.anvorax.identity.model.IdentityContext;
import com.anvorax.profile.service.AudienceService;
import com.anvorax.video.dto.PlaylistRequest;
import com.anvorax.video.dto.PlaylistResponse;
import com.anvorax.video.dto.VideoResponse;
import com.anvorax.video.entity.Playlist;
import com.anvorax.video.repository.PlaylistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class PlaylistService {

	private static final int MAX_VIDEOS = 500;

	private final PlaylistRepository playlistRepository;
	private final VideoService videoService;
	private final AudienceService audienceService;
	private final StorageService storageService;

	public PlaylistResponse create(IdentityContext identity, PlaylistRequest request) {
		Playlist playlist = Playlist.builder()
				.author(Author.from(identity))
				.ownerActorId(identity.actorId().toString())
				.title(request.title())
				.description(request.description())
				.thumbnailKey(request.thumbnailKey())
				.visibility(request.visibility() == null ? Visibility.PUBLIC : request.visibility())
				.build();
		return toResponse(identity, playlistRepository.save(playlist), false);
	}

	public PlaylistResponse update(IdentityContext identity, String playlistId, PlaylistRequest request) {
		Playlist playlist = requireOwned(identity, playlistId);
		playlist.setTitle(request.title());
		playlist.setDescription(request.description());
		if (request.thumbnailKey() != null) {
			playlist.setThumbnailKey(request.thumbnailKey());
		}
		if (request.visibility() != null) {
			playlist.setVisibility(request.visibility());
		}
		return toResponse(identity, playlistRepository.save(playlist), false);
	}

	public void delete(IdentityContext identity, String playlistId) {
		Playlist playlist = requireOwned(identity, playlistId);
		playlist.setDeleted(true);
		playlistRepository.save(playlist);
	}

	public PlaylistResponse addVideo(IdentityContext identity, String playlistId, String videoId) {
		Playlist playlist = requireOwned(identity, playlistId);
		videoService.requireVideo(videoId);
		if (playlist.getVideoIds().size() >= MAX_VIDEOS) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "PLAYLIST_FULL",
					"A playlist holds at most " + MAX_VIDEOS + " videos");
		}
		if (!playlist.getVideoIds().contains(videoId)) {
			playlist.getVideoIds().add(videoId);
			playlistRepository.save(playlist);
		}
		return toResponse(identity, playlist, true);
	}

	public PlaylistResponse removeVideo(IdentityContext identity, String playlistId, String videoId) {
		Playlist playlist = requireOwned(identity, playlistId);
		playlist.getVideoIds().remove(videoId);
		return toResponse(identity, playlistRepository.save(playlist), true);
	}

	/** Moves a video to a new index; the array order <em>is</em> the play order. */
	public PlaylistResponse reorder(IdentityContext identity, String playlistId, String videoId, int position) {
		Playlist playlist = requireOwned(identity, playlistId);
		List<String> ids = playlist.getVideoIds();
		if (!ids.remove(videoId)) {
			throw new BusinessException(HttpStatus.BAD_REQUEST, "NOT_IN_PLAYLIST",
					"That video is not in this playlist");
		}
		ids.add(Math.min(Math.max(position, 0), ids.size()), videoId);
		return toResponse(identity, playlistRepository.save(playlist), true);
	}

	public PlaylistResponse get(IdentityContext identity, String playlistId) {
		Playlist playlist = playlistRepository.findById(playlistId)
				.filter(p -> !p.isDeleted())
				.orElseThrow(() -> ResourceNotFoundException.of("Playlist", playlistId));
		audienceService.requireCanView(identity, playlist.getAuthor(), playlist.getVisibility());
		return toResponse(identity, playlist, true);
	}

	public PageResponse<PlaylistResponse> byOwner(IdentityContext identity, String ownerActorId, Pageable pageable) {
		boolean own = audienceService.isOwn(identity, java.util.UUID.fromString(ownerActorId));
		var page = own
				? playlistRepository.findByOwnerActorIdAndDeletedFalseOrderByCreatedAtDesc(ownerActorId, pageable)
				: playlistRepository.findByOwnerActorIdAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(
						ownerActorId, Visibility.PUBLIC, pageable);
		return PageResponse.from(page.map(playlist -> toResponse(identity, playlist, false)));
	}

	private Playlist requireOwned(IdentityContext identity, String playlistId) {
		Playlist playlist = playlistRepository.findById(playlistId)
				.filter(p -> !p.isDeleted())
				.orElseThrow(() -> ResourceNotFoundException.of("Playlist", playlistId));
		audienceService.requireOwner(identity, playlist.getAuthor());
		return playlist;
	}

	private PlaylistResponse toResponse(IdentityContext identity, Playlist playlist, boolean withVideos) {
		List<VideoResponse> videos = withVideos
				? videoService.byIds(identity, playlist.getVideoIds())
				: List.of();
		return new PlaylistResponse(
				playlist.getId(),
				AuthorView.from(playlist.getAuthor()),
				playlist.getTitle(),
				playlist.getDescription(),
				playlist.getThumbnailKey() == null ? null : storageService.url(playlist.getThumbnailKey()),
				playlist.getVisibility(),
				playlist.getVideoIds().size(),
				videos,
				playlist.getCreatedAt(),
				identity != null && identity.actorId().toString().equals(playlist.getOwnerActorId()));
	}
}
