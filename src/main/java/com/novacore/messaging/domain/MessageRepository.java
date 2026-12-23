package com.novacore.messaging.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MessageRepository extends JpaRepository<Message, UUID> {

	/** Historique chargé par tranches, du plus récent au plus ancien, avant le curseur. */
	@Query("""
			select m from Message m where m.conversationId = :conversationId and m.createdAt < :before
			order by m.createdAt desc""")
	List<Message> history(UUID conversationId, Instant before, Pageable pageable);

	/** Dernier message et nombre de non-lus, pour la liste des conversations. */
	@Query(value = """
			select distinct on (m.conversation_id) m.* from messages m
			where m.conversation_id in (:ids) order by m.conversation_id, m.created_at desc""", nativeQuery = true)
	List<Message> lastOf(Collection<UUID> ids);

	/** @param since dernière lecture du membre ({@link Instant#EPOCH} s'il n'a jamais lu) */
	long countByConversationIdAndSenderIdNotAndCreatedAtAfter(UUID conversationId, UUID userId, Instant since);

	long countBySenderIdAndCreatedAtAfter(UUID senderId, Instant after);

	@Modifying
	@Query("delete from Message m where m.senderId = :userId")
	int deleteAllOf(UUID userId);

}
