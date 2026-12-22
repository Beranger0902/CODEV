package com.novacore.qa.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface VoteRepository extends JpaRepository<Vote, UUID> {

	Optional<Vote> findByTargetTypeAndTargetIdAndVoterId(PostType targetType, UUID targetId, UUID voterId);

	/** Votes d'un membre sur une question et toutes ses réponses (affichage de la page). */
	List<Vote> findByQuestionIdAndVoterId(UUID questionId, UUID voterId);

	@Modifying
	@Query("delete from Vote v where v.targetType = :targetType and v.targetId = :targetId")
	void deleteByTarget(PostType targetType, UUID targetId);

}
