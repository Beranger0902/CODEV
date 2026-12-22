package com.novacore.qa.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AnswerRepository extends JpaRepository<Answer, UUID> {

	long countByAuthorId(UUID authorId);

	long countByAuthorIdAndAcceptedTrue(UUID authorId);


	List<Answer> findByQuestionId(UUID questionId);

	Optional<Answer> findByQuestionIdAndAcceptedTrue(UUID questionId);

	Page<Answer> findByAuthorId(UUID authorId, Pageable pageable);

	@Modifying
	@Query(value = "update qa_answers set score = score + :delta where id = :id", nativeQuery = true)
	void addToScore(UUID id, int delta);

	@Query(value = "select score from qa_answers where id = :id", nativeQuery = true)
	int scoreOf(UUID id);

}
