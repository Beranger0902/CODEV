package com.novacore.qa.application;

import java.util.Optional;
import java.util.UUID;

import com.novacore.qa.application.QaViews.VoteResult;
import com.novacore.qa.domain.Answer;
import com.novacore.qa.domain.AnswerRepository;
import com.novacore.qa.domain.PostType;
import com.novacore.qa.domain.Question;
import com.novacore.qa.domain.QuestionRepository;
import com.novacore.qa.domain.Vote;
import com.novacore.qa.domain.VoteRepository;
import com.novacore.shared.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Votes sur les questions et les réponses : +1, -1, ou 0 pour retirer son vote. Le score est ajusté
 * de l'écart avec le vote précédent par un UPDATE atomique, sans recompter tous les votes.
 */
@Service
@Transactional
public class VoteService {

	private final VoteRepository votes;

	private final QuestionRepository questions;

	private final AnswerRepository answers;

	private final QuestionService questionService;

	private final AnswerService answerService;

	VoteService(VoteRepository votes, QuestionRepository questions, AnswerRepository answers,
			QuestionService questionService, AnswerService answerService) {
		this.votes = votes;
		this.questions = questions;
		this.answers = answers;
		this.questionService = questionService;
		this.answerService = answerService;
	}

	public VoteResult voteQuestion(UUID questionId, Viewer voter, int direction) {
		Question question = questionService.load(questionId);
		int delta = apply(questionId, PostType.QUESTION, questionId, question.getAuthorId(), voter, direction);
		if (delta != 0) {
			questions.addToScore(questionId, delta);
		}
		return new VoteResult(questions.scoreOf(questionId), direction);
	}

	public VoteResult voteAnswer(UUID answerId, Viewer voter, int direction) {
		Answer answer = answerService.load(answerId);
		int delta = apply(answer.getQuestionId(), PostType.ANSWER, answerId, answer.getAuthorId(), voter, direction);
		if (delta != 0) {
			answers.addToScore(answerId, delta);
		}
		return new VoteResult(answers.scoreOf(answerId), direction);
	}

	/** Enregistre le vote et renvoie la variation de score qu'il entraîne. */
	private int apply(UUID questionId, PostType type, UUID targetId, UUID authorId, Viewer voter, int direction) {
		if (direction < -1 || direction > 1) {
			throw ApiException.badRequest("INVALID_VOTE", "Le vote vaut 1, -1, ou 0 pour le retirer.");
		}
		if (authorId.equals(voter.id())) {
			throw ApiException.forbidden("SELF_VOTE", "Vous ne pouvez pas voter pour votre propre contenu.");
		}
		Optional<Vote> existing = votes.findByTargetTypeAndTargetIdAndVoterId(type, targetId, voter.id());
		int previous = existing.map(Vote::getDirection).orElse(0);
		if (direction == previous) {
			return 0;
		}
		if (direction == 0) {
			votes.delete(existing.get());
		}
		else if (existing.isPresent()) {
			existing.get().changeDirection(direction);
		}
		else {
			votes.save(Vote.cast(questionId, type, targetId, voter.id(), direction));
		}
		votes.flush(); // conflit de vote concurrent détecté ici, avant de toucher au score
		return direction - previous;
	}

}
