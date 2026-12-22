package com.novacore.profile.application;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiPredicate;

import com.novacore.profile.application.ProfileViews.BadgeView;
import com.novacore.project.ProjectContribution;
import com.novacore.qa.QaActivity.QaStats;

/**
 * Badges communautaires : attribués automatiquement d'après l'activité sur la plateforme, selon des critères
 * publics ({@code GET /api/v1/badges}). C'est une reconnaissance de la communauté, pas une certification.
 */
enum Badges {

	FIRST_QUESTION("Première question", "A posé au moins une question.",
			(qa, projects) -> qa.questions() >= 1),

	HELPER("Entraide", "A publié au moins 5 réponses.",
			(qa, projects) -> qa.answers() >= 5),

	SOLUTION("Solution reconnue", "Au moins une de ses réponses a été choisie comme solution.",
			(qa, projects) -> qa.acceptedAnswers() >= 1),

	REFERENCE("Référence", "Au moins 10 de ses réponses ont été choisies comme solution.",
			(qa, projects) -> qa.acceptedAnswers() >= 10),

	PROJECT_CONTRIBUTOR("Contributeur de projet", "A terminé au moins une tâche dans un projet CODEV.",
			(qa, projects) -> projects.stream().anyMatch(p -> p.completedTasks() >= 1)),

	PROJECT_LEAD("Porteur de projet", "Est responsable d'un projet CODEV publié.",
			(qa, projects) -> projects.stream()
				.anyMatch(p -> "OWNER".equals(p.role()) && !"DRAFT".equals(p.status()))),

	PROJECT_DELIVERED("Projet livré", "A fait partie d'un projet CODEV mené à son terme.",
			(qa, projects) -> projects.stream().anyMatch(p -> "COMPLETED".equals(p.status())));

	private final String label;

	private final String criteria;

	private final BiPredicate<QaStats, List<ProjectContribution>> rule;

	Badges(String label, String criteria, BiPredicate<QaStats, List<ProjectContribution>> rule) {
		this.label = label;
		this.criteria = criteria;
		this.rule = rule;
	}

	/** @param contributions toutes les participations du membre (pas seulement celles visibles du spectateur) */
	static List<BadgeView> earned(QaStats qa, List<ProjectContribution> contributions) {
		return Arrays.stream(values()).filter(b -> b.rule.test(qa, contributions)).map(Badges::view).toList();
	}

	static List<BadgeView> catalog() {
		return Arrays.stream(values()).map(Badges::view).toList();
	}

	private BadgeView view() {
		return new BadgeView(name(), label, criteria);
	}

}
