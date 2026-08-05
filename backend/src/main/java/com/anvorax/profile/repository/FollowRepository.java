package com.anvorax.profile.repository;

import com.anvorax.profile.entity.Follow;
import com.anvorax.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FollowRepository extends JpaRepository<Follow, UUID> {

	Optional<Follow> findByFollowerIdAndFollowingId(UUID followerId, UUID followingId);

	boolean existsByFollowerIdAndFollowingId(UUID followerId, UUID followingId);

	Page<Follow> findByFollowingIdOrderByCreatedAtDesc(UUID followingId, Pageable pageable);

	Page<Follow> findByFollowerIdOrderByCreatedAtDesc(UUID followerId, Pageable pageable);

	long countByFollowingId(UUID followingId);

	long countByFollowerId(UUID followerId);

	@Query("select f.following from Follow f where f.follower.id = :followerId")
	List<User> findFollowedUsers(@Param("followerId") UUID followerId);

	@Query("select f.following.id from Follow f where f.follower.id = :followerId")
	List<UUID> findFollowedUserIds(@Param("followerId") UUID followerId);

	@Query("select f.follower.id from Follow f where f.following.id = :followingId and f.subscribed = true")
	List<UUID> findSubscriberIds(@Param("followingId") UUID followingId);

	@Query("select f.follower.id from Follow f where f.following.id = :ownerId and f.closeFriend = true")
	List<UUID> findCloseFriendIds(@Param("ownerId") UUID ownerId);

	@Query("""
			select case when count(f) > 0 then true else false end from Follow f
			where f.following.id = :ownerId and f.follower.id = :viewerId and f.closeFriend = true
			""")
	boolean isCloseFriend(@Param("ownerId") UUID ownerId, @Param("viewerId") UUID viewerId);
}
