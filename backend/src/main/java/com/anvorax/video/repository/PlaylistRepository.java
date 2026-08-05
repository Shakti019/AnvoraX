package com.anvorax.video.repository;

import com.anvorax.common.model.Visibility;
import com.anvorax.video.entity.Playlist;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface PlaylistRepository extends MongoRepository<Playlist, String> {

	Page<Playlist> findByOwnerActorIdAndDeletedFalseOrderByCreatedAtDesc(String ownerActorId, Pageable pageable);

	Page<Playlist> findByOwnerActorIdAndVisibilityAndDeletedFalseOrderByCreatedAtDesc(String ownerActorId,
			Visibility visibility, Pageable pageable);

	/** Used to strip a deleted video out of every playlist that referenced it. */
	List<Playlist> findByVideoIdsContaining(String videoId);
}
