package com.novacore.admin.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AnnouncementRepository extends JpaRepository<Announcement, UUID> {

	@Query("""
			select a from Announcement a
			where a.startsAt <= :now and (a.endsAt is null or a.endsAt > :now)
			order by a.level desc, a.startsAt desc""")
	List<Announcement> findActive(Instant now);

	Page<Announcement> findAllByOrderByStartsAtDesc(Pageable pageable);

}
