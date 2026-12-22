package com.novacore.qa.api;

import java.util.UUID;

import com.novacore.qa.api.QaDtos.AnswerRequest;
import com.novacore.qa.api.QaDtos.CommentRequest;
import com.novacore.qa.api.QaDtos.VoteRequest;
import com.novacore.qa.application.AnswerService;
import com.novacore.qa.application.CommentService;
import com.novacore.qa.application.QaInputs.AnswerInput;
import com.novacore.qa.application.QaViews.AnswerSummary;
import com.novacore.qa.application.QaViews.AnswerView;
import com.novacore.qa.application.QaViews.CommentView;
import com.novacore.qa.application.QaViews.QuestionDetail;
import com.novacore.qa.application.QaViews.VoteResult;
import com.novacore.qa.application.Viewer;
import com.novacore.qa.application.VoteService;
import com.novacore.shared.security.CurrentUser;
import com.novacore.shared.web.ClientInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Questions et réponses — réponses")
class AnswerController {

	private final AnswerService answers;

	private final VoteService votes;

	private final CommentService comments;

	AnswerController(AnswerService answers, VoteService votes, CommentService comments) {
		this.answers = answers;
		this.votes = votes;
		this.comments = comments;
	}

	@Operation(summary = "Répondre à une question (15 caractères minimum)")
	@PostMapping("/questions/{id}/answers")
	@ResponseStatus(HttpStatus.CREATED)
	AnswerView answer(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody AnswerRequest r) {
		return answers.answer(id, viewer(jwt), new AnswerInput(r.body(), r.sourceUrl()));
	}

	@Operation(summary = "Modifier sa réponse")
	@PutMapping("/answers/{answerId}")
	AnswerView update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID answerId,
			@Valid @RequestBody AnswerRequest r) {
		return answers.update(answerId, viewer(jwt), new AnswerInput(r.body(), r.sourceUrl()));
	}

	@Operation(summary = "Supprimer une réponse (auteur si non acceptée, ou modérateur)")
	@DeleteMapping("/answers/{answerId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID answerId, HttpServletRequest http) {
		answers.delete(answerId, viewer(jwt), ClientInfo.from(http));
	}

	@Operation(summary = "Marquer comme solution (auteur de la question)")
	@PostMapping("/answers/{answerId}/accept")
	QuestionDetail accept(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID answerId, HttpServletRequest http) {
		return answers.accept(answerId, viewer(jwt), ClientInfo.from(http));
	}

	@Operation(summary = "Retirer la solution (auteur de la question)")
	@DeleteMapping("/answers/{answerId}/accept")
	QuestionDetail unaccept(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID answerId,
			HttpServletRequest http) {
		return answers.unaccept(answerId, viewer(jwt), ClientInfo.from(http));
	}

	@Operation(summary = "Voter pour une réponse (1, -1, ou 0 pour retirer son vote)")
	@PutMapping("/answers/{answerId}/vote")
	VoteResult vote(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID answerId,
			@Valid @RequestBody VoteRequest r) {
		return votes.voteAnswer(answerId, viewer(jwt), r.direction());
	}

	@Operation(summary = "Commenter une réponse")
	@PostMapping("/answers/{answerId}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	CommentView comment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID answerId,
			@Valid @RequestBody CommentRequest r) {
		return comments.commentAnswer(answerId, viewer(jwt), r.body());
	}

	@Operation(summary = "Historique public des réponses d'un membre")
	@GetMapping("/users/{username}/answers")
	@SecurityRequirements
	Page<AnswerSummary> byMember(@PathVariable String username,
			@PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
		return answers.byUsername(username, pageable);
	}

	@Operation(summary = "Mes réponses")
	@GetMapping("/me/answers")
	Page<AnswerSummary> mine(@AuthenticationPrincipal Jwt jwt,
			@PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
		return answers.byAuthor(CurrentUser.id(jwt), pageable);
	}

	private static Viewer viewer(Jwt jwt) {
		return new Viewer(CurrentUser.id(jwt), CurrentUser.isModerator(jwt));
	}

}
