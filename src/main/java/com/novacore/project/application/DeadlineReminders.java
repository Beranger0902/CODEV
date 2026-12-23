package com.novacore.project.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.novacore.notification.Notice;
import com.novacore.notification.Notifier;
import com.novacore.project.domain.MilestoneRepository;
import com.novacore.project.domain.Project;
import com.novacore.project.domain.ProjectRepository;
import com.novacore.project.domain.TaskRepository;
import com.novacore.project.domain.TaskRepository.DueItem;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rappels d'échéance (catalogue §9) : une tâche due aujourd'hui ou demain prévient la personne assignée,
 * un jalon dû dans les deux jours prévient les responsables du projet. Un seul rappel par échéance.
 */
@Component
class DeadlineReminders {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH);

	private final TaskRepository tasks;

	private final MilestoneRepository milestones;

	private final ProjectRepository projects;

	private final Notifier notifier;

	private final Clock clock;

	DeadlineReminders(TaskRepository tasks, MilestoneRepository milestones, ProjectRepository projects,
			Notifier notifier, Clock clock) {
		this.tasks = tasks;
		this.milestones = milestones;
		this.projects = projects;
		this.notifier = notifier;
		this.clock = clock;
	}

	@Scheduled(initialDelayString = "${novacore.project.reminders-initial-delay:PT2M}",
			fixedDelayString = "${novacore.project.reminders-interval:PT1H}")
	@Transactional
	public void send() {
		LocalDate today = LocalDate.now(clock);
		List<DueItem> dueTasks = tasks.dueSoon(today, today.plusDays(1));
		List<DueItem> dueMilestones = milestones.dueSoon(today, today.plusDays(2));
		if (dueTasks.isEmpty() && dueMilestones.isEmpty()) {
			return;
		}
		Map<UUID, Project> byId = projects
			.findAllById(Stream.concat(dueTasks.stream(), dueMilestones.stream())
				.map(DueItem::getProjectId)
				.collect(Collectors.toSet()))
			.stream()
			.collect(Collectors.toMap(Project::getId, Function.identity()));
		for (DueItem task : dueTasks) {
			Project project = byId.get(task.getProjectId());
			if (project != null && project.isMember(task.getRecipientId())) {
				notifier.notify(new Notice(task.getRecipientId(), null, "TASK_DUE",
						"Échéance proche : " + task.getTitle(), "À rendre le " + DAY.format(task.getDueDate()) + " — "
								+ project.getName(), "/projects/" + project.getId() + "/board"));
			}
		}
		for (DueItem milestone : dueMilestones) {
			Project project = byId.get(milestone.getProjectId());
			if (project != null) {
				notifier.notifyAll(ProjectNotices.managers(project), null, "MILESTONE_DUE",
						"Jalon proche : " + milestone.getTitle(), "Prévu le " + DAY.format(milestone.getDueDate())
								+ " — " + project.getName(), "/projects/" + project.getId() + "/milestones");
			}
		}
		if (!dueTasks.isEmpty()) {
			tasks.markReminded(dueTasks.stream().map(DueItem::getId).toList(), clock.instant());
		}
		if (!dueMilestones.isEmpty()) {
			milestones.markReminded(dueMilestones.stream().map(DueItem::getId).toList(), clock.instant());
		}
	}

}
