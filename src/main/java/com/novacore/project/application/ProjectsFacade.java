package com.novacore.project.application;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.novacore.project.ProjectCard;
import com.novacore.project.ProjectContribution;
import com.novacore.project.Projects;
import com.novacore.project.domain.Project;
import com.novacore.project.domain.ProjectRepository;
import com.novacore.project.domain.ProjectStatus;
import com.novacore.project.domain.TaskRepository;
import com.novacore.project.domain.TaskRepository.ProjectTaskCount;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(readOnly = true)
class ProjectsFacade implements Projects {

	private final ProjectRepository projects;

	private final TaskRepository tasks;

	ProjectsFacade(ProjectRepository projects, TaskRepository tasks) {
		this.projects = projects;
		this.tasks = tasks;
	}

	@Override
	public List<ProjectContribution> contributionsOf(UUID userId, UUID viewerId) {
		Map<UUID, Long> done = tasks.countDoneByAssignee(userId)
			.stream()
			.collect(Collectors.toMap(ProjectTaskCount::getProjectId, ProjectTaskCount::getTotal));
		return projects.findAllByMember(userId)
			.stream()
			.filter(p -> p.isVisibleTo(viewerId) && (p.getStatus() != ProjectStatus.DRAFT || p.isMember(viewerId)))
			.flatMap(p -> p.memberOf(userId)
				.map(m -> new ProjectContribution(p.getId(), p.getName(), p.getStatus().name(), m.getRole().name(),
						m.getJoinedAt(), Set.copyOf(p.getTechnologyIds()), done.getOrDefault(p.getId(), 0L)))
				.stream())
			.sorted(Comparator.comparing(ProjectContribution::joinedAt).reversed())
			.toList();
	}

	@Override
	public Optional<ProjectCard> visibleCard(UUID projectId, UUID viewerId) {
		return projects.findById(projectId)
			.filter(p -> p.isVisibleTo(viewerId) && (p.getStatus() != ProjectStatus.DRAFT || p.isMember(viewerId)))
			.map(p -> new ProjectCard(p.getId(), p.getName(), p.getStatus().name(), summary(p),
					Set.copyOf(p.getTechnologyIds()), p.acceptsApplications()));
	}

	private static String summary(Project project) {
		String text = project.getProblem() != null ? project.getProblem() : project.getDescription();
		return text == null || text.length() <= 280 ? text : text.substring(0, 280) + "…";
	}

	@Override
	public boolean isMember(UUID projectId, UUID userId) {
		return projectId != null && projects.findById(projectId).map(p -> p.isMember(userId)).orElse(false);
	}

}
