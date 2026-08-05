package com.anvorax.community.repository;

import com.anvorax.community.entity.Community;
import com.anvorax.community.model.CommunityModels.CommunityVisibility;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CommunityRepository extends JpaRepository<Community, UUID> {

	Optional<Community> findBySlugIgnoreCaseAndDeletedFalse(String slug);

	Page<Community> findByDeletedFalseOrderByCreatedAtDesc(Pageable pageable);

	Page<Community> findByVisibilityAndDeletedFalseOrderByCreatedAtDesc(CommunityVisibility visibility, Pageable pageable);

	Page<Community> findByNameContainingIgnoreCaseAndDeletedFalseOrderByCreatedAtDesc(String query, Pageable pageable);
}