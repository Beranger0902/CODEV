package com.novacore.admin.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import com.novacore.admin.DashboardContributor;
import com.novacore.admin.DashboardContributor.Alert;
import com.novacore.admin.DashboardContributor.Indicator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Assemble le tableau de bord à partir des contributions de chaque module. */
@Service
@Transactional(readOnly = true)
public class AdminDashboardService {

	private static final Map<String, Integer> SEVERITY_RANK = Map.of("CRITICAL", 0, "WARNING", 1, "INFO", 2);

	private final List<DashboardContributor> contributors;

	private final Clock clock;

	AdminDashboardService(List<DashboardContributor> contributors, Clock clock) {
		this.contributors = contributors.stream().sorted(Comparator.comparingInt(DashboardContributor::order)).toList();
		this.clock = clock;
	}

	public Dashboard dashboard(int days) {
		int period = Math.clamp(days, 1, 365);
		Instant now = clock.instant();
		Instant since = now.minus(Duration.ofDays(period));
		List<Section> sections = contributors.stream()
			.map(c -> new Section(c.section(), c.indicators(since, now)))
			.toList();
		List<Alert> alerts = contributors.stream()
			.flatMap(c -> c.alerts(now).stream())
			.filter(a -> a.count() > 0)
			.sorted(Comparator.comparingInt(a -> SEVERITY_RANK.getOrDefault(a.severity(), 3)))
			.toList();
		return new Dashboard(since, now, period, alerts, sections);
	}

	public record Section(String name, List<Indicator> indicators) {
	}

	public record Dashboard(Instant from, Instant to, int days, List<Alert> alerts, List<Section> sections) {
	}

}
