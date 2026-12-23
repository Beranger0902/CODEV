package com.novacore.project.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProjectInvitationRepository extends JpaRepository<ProjectInvitation, UUID> {

	Optional<ProjectInvitation> findByProjectIdAndInviteeIdAndStatus(UUID projectId, UUID inviteeId,
			InvitationStatus status);

	List<ProjectInvitation> findByInviteeIdAndStatusOrderByCreatedAtDesc(UUID inviteeId, InvitationStatus status);

	List<ProjectInvitation> findByProjectIdAndStatusOrderByCreatedAtDesc(UUID projectId, InvitationStatus status);

	@Modifying
	@Query("delete from ProjectInvitation i where i.inviteeId = :userId or i.inviterId = :userId")
	int deleteAllOf(UUID userId);

}
