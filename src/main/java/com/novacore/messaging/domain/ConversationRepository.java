package com.novacore.messaging.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

	Optional<Conversation> findByParticipantAAndParticipantB(UUID participantA, UUID participantB);

	/** Conversations d'un membre, archivées ou non, de la plus récemment active à la plus ancienne. */
	@Query("""
			select c from Conversation c
			where (c.participantA = :userId and c.aArchived = :archived)
			   or (c.participantB = :userId and c.bArchived = :archived)
			order by c.lastMessageAt desc""")
	Page<Conversation> ofUser(UUID userId, boolean archived, Pageable pageable);

	@Query("select c from Conversation c where c.participantA = :userId or c.participantB = :userId")
	List<Conversation> allOf(UUID userId);

	/** Conversations ouvertes par ce membre depuis cette date (limite des premiers contacts). */
	long countByStartedByAndCreatedAtAfter(UUID startedBy, Instant since);

	/** Messages non lus d'un membre, toutes conversations confondues. */
	@Query(value = """
			select count(*) from messages m join conversations c on c.id = m.conversation_id
			where m.sender_id <> :userId
			  and ((c.participant_a = :userId and (c.a_last_read_at is null or m.created_at > c.a_last_read_at))
			    or (c.participant_b = :userId and (c.b_last_read_at is null or m.created_at > c.b_last_read_at)))""",
			nativeQuery = true)
	long unreadTotal(UUID userId);

}
