package com.novacore.qa.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface QuestionRepository extends JpaRepository<Question, UUID> {

	long countByAuthorId(UUID authorId);


	/**
	 * Recherche avec filtres optionnels (statut, catégorie, technologie, mot-clé, sans réponse, texte).
	 * Un paramètre nul désactive le filtre correspondant ; pour le texte, c'est la chaîne vide
	 * (un null serait typé {@code bytea} par PostgreSQL dans {@code lower()}).
	 */
	@Query("""
			select q from Question q
			where (:status is null or q.status = :status)
			  and (:category is null or q.category = :category)
			  and (:technologyId is null or :technologyId member of q.technologyIds)
			  and (:tag is null or :tag member of q.tags)
			  and (:unanswered = false or q.answerCount = 0)
			  and (:term = '' or lower(q.title) like lower(concat('%', :term, '%'))
			       or lower(q.body) like lower(concat('%', :term, '%')))""")
	Page<Question> search(QuestionStatus status, QuestionCategory category, UUID technologyId, String tag,
			boolean unanswered, String term, Pageable pageable);

	Page<Question> findByAuthorId(UUID authorId, Pageable pageable);

	/** Questions non fermées partageant au moins une technologie, les mieux notées d'abord. */
	@Query("""
			select distinct q from Question q join q.technologyIds t
			where t in :technologyIds and q.id <> :excludedId
			  and q.status <> com.novacore.qa.domain.QuestionStatus.CLOSED
			order by q.score desc, q.createdAt desc""")
	List<Question> findSimilar(Collection<UUID> technologyIds, UUID excludedId, Pageable pageable);

	// --- compteurs : UPDATE atomiques, sans risque de perdre une mise à jour concurrente ---

	@Modifying
	@Query(value = "update qa_questions set score = score + :delta where id = :id", nativeQuery = true)
	void addToScore(UUID id, int delta);

	@Query(value = "select score from qa_questions where id = :id", nativeQuery = true)
	int scoreOf(UUID id);

	@Modifying
	@Query(value = """
			update qa_questions set answer_count = answer_count + :delta, last_activity_at = :at
			where id = :id""", nativeQuery = true)
	void addToAnswerCount(UUID id, int delta, Instant at);

	@Modifying
	@Query(value = "update qa_questions set view_count = view_count + 1 where id = :id", nativeQuery = true)
	void incrementViews(UUID id);

	@Modifying
	@Query(value = "update qa_questions set last_activity_at = :at where id = :id", nativeQuery = true)
	void touch(UUID id, Instant at);

	/** Étiquettes commençant par {@code prefix}, les plus utilisées d'abord (suggestions de recherche). */
	@Query(value = """
			select t.tag from qa_question_tags t
			where t.tag like :prefix || '%'
			group by t.tag
			order by count(*) desc, t.tag
			limit :limit""", nativeQuery = true)
	List<String> popularTags(String prefix, int limit);

}
