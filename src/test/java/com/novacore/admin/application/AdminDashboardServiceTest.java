package com.novacore.admin.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import com.novacore.admin.DashboardContributor;
import org.junit.jupiter.api.Test;

class AdminDashboardServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");

	@Test
	void sectionsFollowOrderAndAlertsAreSortedBySeverity() {
		AdminDashboardService service = new AdminDashboardService(List.of(
				contributor("Plateforme", 900, List.of(DashboardContributor.Alert.critical("EVENTS_STUCK", "x", 2))),
				contributor("Membres", 10, List.of(DashboardContributor.Alert.warning("QUIET", "rien", 0))),
				contributor("Modération", 20, List.of(DashboardContributor.Alert.warning("BACKLOG", "y", 3)))),
				Clock.fixed(NOW, ZoneOffset.UTC));

		var dashboard = service.dashboard(30);

		assertThat(dashboard.sections()).extracting(AdminDashboardService.Section::name)
			.containsExactly("Membres", "Modération", "Plateforme");
		assertThat(dashboard.alerts()).extracting(DashboardContributor.Alert::code)
			.containsExactly("EVENTS_STUCK", "BACKLOG");
		assertThat(dashboard.from()).isEqualTo(NOW.minus(Duration.ofDays(30)));
		assertThat(dashboard.sections().get(0).indicators().get(0).value()).isEqualTo(30);
	}

	@Test
	void periodIsClamped() {
		AdminDashboardService service = new AdminDashboardService(List.of(), Clock.fixed(NOW, ZoneOffset.UTC));
		assertThat(service.dashboard(0).days()).isEqualTo(1);
		assertThat(service.dashboard(10_000).days()).isEqualTo(365);
	}

	/** L'indicateur renvoie la durée de la période en jours, pour vérifier les bornes transmises. */
	private static DashboardContributor contributor(String section, int order, List<DashboardContributor.Alert> alerts) {
		return new DashboardContributor() {

			@Override
			public String section() {
				return section;
			}

			@Override
			public int order() {
				return order;
			}

			@Override
			public List<Indicator> indicators(Instant since, Instant now) {
				return List.of(new Indicator("days", "Jours", Duration.between(since, now).toDays()));
			}

			@Override
			public List<Alert> alerts(Instant now) {
				return alerts;
			}

		};
	}

}
