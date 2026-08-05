package com.anvorax.celebrity.repository;

import com.anvorax.celebrity.entity.CelebrityReign;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CelebrityReignRepository extends JpaRepository<CelebrityReign, UUID> {

	Optional<CelebrityReign> findFirstByReigningTrueOrderByStartedAtDesc();

	List<CelebrityReign> findTop12ByOrderByStartedAtDesc();

	/**
	 * Defensive: if two reigns ever ended up flagged at once (a crash between the
	 * two writes of a handover), this is what lets the next pass clean it up.
	 */
	List<CelebrityReign> findByReigningTrue();
}
