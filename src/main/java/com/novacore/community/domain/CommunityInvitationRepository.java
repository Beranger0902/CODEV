package com.novacore.community.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CommunityInvitationRepository extends JpaRepository<CommunityInvitation, UUID> {

	Optional<CommunityInvitation> findByCommunityIdAndInviteeIdAndStatus(UUID communityId, UUID inviteeId,
			InvitationStatus status);

	List<CommunityInvitation> findByInviteeIdAndStatusOrderByCreatedAtDesc(UUID inviteeId, InvitationStatus status);

	List<CommunityInvitation> findByCommunityIdAndStatusOrderByCreatedAtDesc(UUID communityId,
			InvitationStatus status);

	@Modifying
	@Query("delete from CommunityInvitation i where i.inviteeId = :userId or i.inviterId = :userId")
	int deleteAllOf(UUID userId);

}
