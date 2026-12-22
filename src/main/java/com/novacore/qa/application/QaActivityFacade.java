package com.novacore.qa.application;

import java.util.UUID;

import com.novacore.qa.QaActivity;
import com.novacore.qa.domain.AnswerRepository;
import com.novacore.qa.domain.QuestionRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(readOnly = true)
class QaActivityFacade implements QaActivity {

	private final QuestionRepository questions;

	private final AnswerRepository answers;

	QaActivityFacade(QuestionRepository questions, AnswerRepository answers) {
		this.questions = questions;
		this.answers = answers;
	}

	@Override
	public QaStats statsOf(UUID userId) {
		return new QaStats(questions.countByAuthorId(userId), answers.countByAuthorId(userId),
				answers.countByAuthorIdAndAcceptedTrue(userId));
	}

}
