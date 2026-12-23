package com.novacore.messaging.domain;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface UserBlockRepository extends JpaRepository<UserBlock, UserBlock.Key> {

	/** Blocage dans un sens ou dans l'autre. */
	@Query("""
			select count(b) > 0 from UserBlock b
			where (b.id.blockerId = :a and b.id.blockedId = :b) or (b.id.blockerId = :b and b.id.blockedId = :a)""")
	boolean blockedEitherWay(UUID a, UUID b);

	@Query("select b from UserBlock b where b.id.blockerId = :userId order by b.createdAt desc")
	List<UserBlock> blockedBy(UUID userId);

	@Modifying
	@Query("delete from UserBlock b where b.id.blockerId = :userId or b.id.blockedId = :userId")
	int deleteAllOf(UUID userId);

}
