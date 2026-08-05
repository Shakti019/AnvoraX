package com.anvorax.celebrity.repository;

import com.anvorax.celebrity.entity.EngagementSignal;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface EngagementSignalRepository extends JpaRepository<EngagementSignal, UUID> {

	/**
	 * The scoring window, newest first.
	 *
	 * <p>Rows come back rather than a {@code group by} because each one is decayed
	 * by its own age before it is summed — an aggregate would have to throw the
	 * timestamps away first. {@code Pageable} caps the read so a traffic spike
	 * cannot turn the scheduled pass into an unbounded load.
	 */
	@Query("select s from EngagementSignal s where s.occurredAt >= :since order by s.occurredAt desc")
	List<EngagementSignal> window(@Param("since") Instant since, Pageable pageable);

	long countByOccurredAtGreaterThanEqual(Instant since);

	@Modifying
	@Query("delete from EngagementSignal s where s.occurredAt < :cutoff")
	int purgeBefore(@Param("cutoff") Instant cutoff);
}
