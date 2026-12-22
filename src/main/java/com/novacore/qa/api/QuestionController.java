package com.novacore.qa.api;

import java.util.List;
import java.util.UUID;

import com.novacore.qa.api.QaDtos.CloseRequest;
import com.novacore.qa.api.QaDtos.CommentRequest;
import com.novacore.qa.api.QaDtos.QuestionRequest;
import com.novacore.qa.api.QaDtos.VoteRequest;
import com.novacore.qa.application.CommentService;
import com.novacore.qa.application.QaInputs.QuestionInput;
import com.novacore.qa.application.QaViews.CategoryView;
import com.novacore.qa.application.QaViews.CommentView;
import com.novacore.qa.application.QaViews.QuestionDetail;
import com.novacore.qa.application.QaViews.QuestionSummary;
import com.novacore.qa.application.QaViews.VoteResult;
import com.novacore.qa.application.QuestionService;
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
import org.springframework.lang.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Questions et réponses")
class QuestionController {

	private final QuestionService questions;

	private final VoteService votes;

	private final CommentService comments;

	QuestionController(QuestionService questions, VoteService votes, CommentService comments) {
		this.questions = questions;
		this.votes = votes;
		this.comments = comments;
	}

	@Operation(summary = "Rechercher des questions (filtres : status, category, technologyId, tag, unanswered, "
			+ "search ; tri : createdAt, score, lastActivityAt)")
	@GetMapping("/questions")
	@SecurityRequirements
	Page<QuestionSummary> search(@RequestParam(required = false) String status,
			@RequestParam(required = false) String category,
			@RequestParam(required = false) UUID technologyId, @RequestParam(required = false) String tag,
			@RequestParam(defaultValue = "false") boolean unanswered, @RequestParam(required = false) String search,
			@PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
		return questions.search(status, category, technologyId, tag, unanswered, search, pageable);
	}

	@Operation(summary = "Catégories de questions et leurs libellés")
	@GetMapping("/questions/categories")
	@SecurityRequirements
	List<CategoryView> categories() {
		return QuestionService.categories();
	}

	@Operation(summary = "Historique public des questions d'un membre")
	@GetMapping("/users/{username}/questions")
	@SecurityRequirements
	Page<QuestionSummary> byMember(@PathVariable String username,
			@PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
		return questions.byUsername(username, pageable);
	}

	@Operation(summary = "Consulter une question avec ses réponses et commentaires")
	@GetMapping("/questions/{id}")
	@SecurityRequirements
	QuestionDetail get(@PathVariable UUID id, @AuthenticationPrincipal @Nullable Jwt jwt) {
		return questions.get(id, viewer(jwt));
	}

	@Operation(summary = "Questions similaires (technologies communes)")
	@GetMapping("/questions/{id}/similar")
	@SecurityRequirements
	List<QuestionSummary> similar(@PathVariable UUID id) {
		return questions.similar(id);
	}

	@Operation(summary = "Poser une question")
	@PostMapping("/questions")
	@ResponseStatus(HttpStatus.CREATED)
	QuestionDetail ask(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody QuestionRequest r,
			HttpServletRequest http) {
		return questions.ask(viewer(jwt), toInput(r), ClientInfo.from(http));
	}

	@Operation(summary = "Modifier sa question")
	@PutMapping("/questions/{id}")
	QuestionDetail update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody QuestionRequest r, HttpServletRequest http) {
		return questions.update(id, viewer(jwt), toInput(r), ClientInfo.from(http));
	}

	@Operation(summary = "Fermer une question (auteur ou modérateur)")
	@PostMapping("/questions/{id}/close")
	QuestionDetail close(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody(required = false) @Nullable CloseRequest r, HttpServletRequest http) {
		return questions.close(id, viewer(jwt), r != null ? r.reason() : null, ClientInfo.from(http));
	}

	@Operation(summary = "Rouvrir une question (modérateur, ou auteur s'il l'a fermée)")
	@PostMapping("/questions/{id}/reopen")
	QuestionDetail reopen(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, HttpServletRequest http) {
		return questions.reopen(id, viewer(jwt), ClientInfo.from(http));
	}

	@Operation(summary = "Supprimer une question (auteur tant qu'il n'y a pas de réponse, ou modérateur)")
	@DeleteMapping("/questions/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, HttpServletRequest http) {
		questions.delete(id, viewer(jwt), ClientInfo.from(http));
	}

	@Operation(summary = "Voter pour une question (1, -1, ou 0 pour retirer son vote)")
	@PutMapping("/questions/{id}/vote")
	VoteResult vote(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody VoteRequest r) {
		return votes.voteQuestion(id, viewer(jwt), r.direction());
	}

	@Operation(summary = "Commenter une question")
	@PostMapping("/questions/{id}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	CommentView comment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
			@Valid @RequestBody CommentRequest r) {
		return comments.commentQuestion(id, viewer(jwt), r.body());
	}

	@Operation(summary = "Supprimer un commentaire (auteur ou modérateur)")
	@DeleteMapping("/qa-comments/{commentId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteComment(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID commentId, HttpServletRequest http) {
		comments.delete(commentId, viewer(jwt), ClientInfo.from(http));
	}

	@Operation(summary = "Mes questions")
	@GetMapping("/me/questions")
	Page<QuestionSummary> mine(@AuthenticationPrincipal Jwt jwt,
			@PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
		return questions.byAuthor(CurrentUser.id(jwt), pageable);
	}

	private static Viewer viewer(@Nullable Jwt jwt) {
		return jwt == null ? Viewer.ANONYMOUS : new Viewer(CurrentUser.id(jwt), CurrentUser.isModerator(jwt));
	}

	private static QuestionInput toInput(QuestionRequest r) {
		return new QuestionInput(r.title(), r.body(), r.codeSnippet(), r.errorMessage(), r.expectedResult(),
				r.attempts(), r.technologyIds(), r.tags(), r.category());
	}

}
