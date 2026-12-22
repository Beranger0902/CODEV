package com.novacore.profile.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.novacore.profile.application.ProfileViews.BadgeView;
import com.novacore.profile.application.ProfileViews.CertificationView;
import com.novacore.profile.application.ProfileViews.ExperienceView;
import com.novacore.profile.application.ProfileViews.Location;
import com.novacore.profile.application.ProfileViews.ProfileDetail;
import org.junit.jupiter.api.Test;

class ProfilePrintPageTest {

	private static ProfileDetail profile(String displayName, String bio) {
		return new ProfileDetail(UUID.randomUUID(), "awa", displayName, null, "Développeuse <b>backend</b>", bio,
				new Location("BJ", "Cotonou", null), "SENIOR", "OPEN_TO_COLLABORATE", false, null, null, "PUBLIC", true,
				List.of(), List.of(), List.of(),
				List.of(new ExperienceView(UUID.randomUUID(), "Ingénieure", "Banque \"X\"", null, "FULL_TIME",
						LocalDate.of(2023, 1, 1), null, true, null)),
				List.of(),
				List.of(new CertificationView(UUID.randomUUID(), "OCP Java", "Oracle", LocalDate.of(2024, 3, 1), null,
						false, null, "https://example.org/c/1", false)),
				List.of(), List.of(), List.of(new BadgeView("HELPER", "Entraide", "A publié au moins 5 réponses.")),
				false);
	}

	@Test
	void everyUserTextIsEscaped() {
		String html = ProfilePrintPage.render(
				profile("<script>alert('x')</script>", "Ligne 1\n<img src=x onerror=alert(1)>"), LocalDate.of(2026, 12, 22));
		assertThat(html).doesNotContain("<script>alert").doesNotContain("<img src=x").doesNotContain("<b>backend</b>");
		assertThat(html).contains("&lt;script&gt;").contains("Ligne 1<br>&lt;img").contains("Banque &quot;X&quot;");
	}

	@Test
	void sectionsAreLabelledByNature() {
		String html = ProfilePrintPage.render(profile("Awa", null), LocalDate.of(2026, 12, 22));
		assertThat(html).contains("Expériences professionnelles").contains("aujourd'hui")
			.contains("Certifications (déclarées)").contains("Badges communautaires").contains("Cotonou, BJ")
			.doesNotContain("À propos");
	}

}
