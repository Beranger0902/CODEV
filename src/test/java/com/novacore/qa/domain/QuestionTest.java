package com.novacore.qa.domain;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class QuestionTest {

	private final Instant now = Instant.parse("2026-12-22T10:00:00Z");

	private final UUID author = UUID.randomUUID();

	private final UUID moderator = UUID.randomUUID();

	private Question question() {
		return Question.ask(author, "Pourquoi mon conteneur refuse la connexion ?", "Contexte détaillé…", now);
	}

	@Test
	void newQuestionIsOpen() {
		Question question = question();

		assertThat(question.getStatus()).isEqualTo(QuestionStatus.OPEN);
		assertThat(question.isAuthor(author)).isTrue();
		assertThat(question.getLastActivityAt()).isEqualTo(now);
	}

	@Test
	void categoryDefaultsToOtherAndCanChange() {
		Question question = question();
		assertThat(question.getCategory()).isEqualTo(QuestionCategory.OTHER);

		question.categorize(QuestionCategory.SECURITY);

		assertThat(question.getCategory()).isEqualTo(QuestionCategory.SECURITY);
		assertThat(QuestionCategory.SECURITY.label()).isEqualTo("Sécurité");
	}

	@Test
	void acceptingAnAnswerResolvesTheQuestion() {
		Question question = question();
		UUID answer = UUID.randomUUID();

		question.accept(answer);

		assertThat(question.getStatus()).isEqualTo(QuestionStatus.RESOLVED);
		assertThat(question.getAcceptedAnswerId()).isEqualTo(answer);
	}

	@Test
	void clearingTheSolutionReopensTheQuestion() {
		Question question = question();
		question.accept(UUID.randomUUID());

		question.clearAcceptedAnswer();

		assertThat(question.getStatus()).isEqualTo(QuestionStatus.OPEN);
		assertThat(question.getAcceptedAnswerId()).isNull();
	}

	@Test
	void closedQuestionCannotReceiveASolution() {
		Question question = question();
		question.close(author, "doublon");

		assertThatIllegalStateException().isThrownBy(() -> question.accept(UUID.randomUUID()));
	}

	@Test
	void clearingTheSolutionKeepsAClosedQuestionClosed() {
		Question question = question();
		question.accept(UUID.randomUUID());
		question.close(moderator, "hors sujet");

		question.clearAcceptedAnswer();

		assertThat(question.getStatus()).isEqualTo(QuestionStatus.CLOSED);
	}

	@Test
	void reopeningRestoresResolvedStateWhenASolutionExists() {
		Question question = question();
		question.accept(UUID.randomUUID());
		question.close(moderator, "hors sujet");

		question.reopen();

		assertThat(question.getStatus()).isEqualTo(QuestionStatus.RESOLVED);
		assertThat(question.getClosedBy()).isNull();
		assertThat(question.getCloseReason()).isNull();
	}

	@Test
	void reopeningWithoutSolutionGivesAnOpenQuestion() {
		Question question = question();
		question.close(author, null);

		question.reopen();

		assertThat(question.getStatus()).isEqualTo(QuestionStatus.OPEN);
	}

}
