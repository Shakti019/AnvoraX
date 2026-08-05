package com.anvorax.profile.repository;

import com.anvorax.profile.entity.CreatorProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CreatorProfileRepository extends JpaRepository<CreatorProfile, UUID> {

	Optional<CreatorProfile> findByUserId(UUID userId);

	/**
	 * Counter updates go through targeted UPDATE statements so concurrent
	 * follows cannot clobber each other via read-modify-write.
	 */
	@Modifying
	@Query("update CreatorProfile p set p.followerCount = p.followerCount + :delta where p.user.id = :userId")
	void addFollowers(@Param("userId") UUID userId, @Param("delta") long delta);

	@Modifying
	@Query("update CreatorProfile p set p.followingCount = p.followingCount + :delta where p.user.id = :userId")
	void addFollowing(@Param("userId") UUID userId, @Param("delta") long delta);

	@Modifying
	@Query("update CreatorProfile p set p.subscriberCount = p.subscriberCount + :delta where p.user.id = :userId")
	void addSubscribers(@Param("userId") UUID userId, @Param("delta") long delta);

	@Modifying
	@Query("update CreatorProfile p set p.contentCount = p.contentCount + :delta where p.user.id = :userId")
	void addContent(@Param("userId") UUID userId, @Param("delta") long delta);

	@Modifying
	@Query("update CreatorProfile p set p.totalViews = p.totalViews + :delta where p.user.id = :userId")
	void addViews(@Param("userId") UUID userId, @Param("delta") long delta);
}
