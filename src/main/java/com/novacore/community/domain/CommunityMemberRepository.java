package com.novacore.community.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CommunityMemberRepository extends JpaRepository<CommunityMember, UUID> {

	Optional<CommunityMember> findByCommunityIdAndUserId(UUID communityId, UUID userId);

	Page<CommunityMember> findByCommunityIdAndStatusOrderByJoinedAtAsc(UUID communityId, MemberStatus status,
			Pageable pageable);

	List<CommunityMember> findByCommunityIdAndStatusAndRoleIn(UUID communityId, MemberStatus status,
			Collection<MemberRole> roles);

	List<CommunityMember> findByCommunityIdAndStatus(UUID communityId, MemberStatus status);

	List<CommunityMember> findByUserId(UUID userId);

	/** Dernières adhésions, pour l'activité récente. */
	List<CommunityMember> findTop10ByCommunityIdAndStatusOrderByJoinedAtDesc(UUID communityId, MemberStatus status);

	@Query("select m.communityId from CommunityMember m where m.userId = :userId and m.status = :status")
	List<UUID> communityIdsOf(UUID userId, MemberStatus status);

	@Modifying
	@Query("delete from CommunityMember m where m.userId = :userId")
	int deleteAllOf(UUID userId);

}
