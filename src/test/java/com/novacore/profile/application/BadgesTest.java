package com.novacore.profile.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.novacore.profile.application.ProfileViews.BadgeView;
import com.novacore.project.ProjectContribution;
import com.novacore.qa.QaActivity.QaStats;
import org.junit.jupiter.api.Test;

class BadgesTest {

	private static ProjectContribution project(String status, String role, long completedTasks) {
		return new ProjectContribution(UUID.randomUUID(), "P", status, role, Instant.EPOCH, Set.of(), completedTasks);
	}

	private static List<String> codes(QaStats qa, List<ProjectContribution> projects) {
		return Badges.earned(qa, projects).stream().map(BadgeView::code).toList();
	}

	@Test
	void newcomerHasNoBadge() {
		assertThat(codes(new QaStats(0, 0, 0), List.of())).isEmpty();
	}

	@Test
	void qaThresholds() {
		assertThat(codes(new QaStats(1, 4, 1), List.of())).containsExactly("FIRST_QUESTION", "SOLUTION");
		assertThat(codes(new QaStats(0, 12, 10), List.of())).containsExactly("HELPER", "SOLUTION", "REFERENCE");
	}

	@Test
	void projectBadgesIgnoreDraftsForLeadership() {
		assertThat(codes(new QaStats(0, 0, 0), List.of(project("DRAFT", "OWNER", 0)))).isEmpty();
		assertThat(codes(new QaStats(0, 0, 0), List.of(project("IN_PROGRESS", "OWNER", 0))))
			.containsExactly("PROJECT_LEAD");
		assertThat(codes(new QaStats(0, 0, 0), List.of(project("COMPLETED", "CONTRIBUTOR", 3))))
			.containsExactly("PROJECT_CONTRIBUTOR", "PROJECT_DELIVERED");
	}

	@Test
	void catalogListsEveryBadgeWithItsCriteria() {
		assertThat(BadgeCatalog.all()).hasSize(Badges.values().length)
			.allSatisfy(b -> assertThat(b.criteria()).isNotBlank());
	}

}
