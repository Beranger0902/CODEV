package com.novacore.project.application;

import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;

import com.novacore.identity.AccountDeleted;
import com.novacore.project.domain.MemberRole;
import com.novacore.project.domain.Project;
import com.novacore.project.domain.ProjectApplicationRepository;
import com.novacore.project.domain.ProjectInvitationRepository;
import com.novacore.project.domain.ProjectMember;
import com.novacore.project.domain.ProjectRepository;
import com.novacore.project.domain.TaskRepository;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.web.ClientInfo;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Compte supprimé : il quitte ses équipes sans laisser de projet orphelin.
 * <ul>
 * <li>projet dont il était le seul membre : supprimé (c'était son contenu personnel) ;</li>
 * <li>projet qu'il dirigeait avec d'autres : la responsabilité passe au mainteneur le plus ancien,
 * à défaut au contributeur le plus ancien ;</li>
 * <li>ses tâches redeviennent non assignées, ses candidatures et invitations sont effacées.</li>
 * </ul>
 */
@Component
class ProjectAccountCleanup {

	private final ProjectRepository projects;

	private final TaskRepository tasks;

	private final ProjectApplicationRepository applications;

	private final ProjectInvitationRepository invitations;

	private final AuditLogger audit;

	ProjectAccountCleanup(ProjectRepository projects, TaskRepository tasks, ProjectApplicationRepository applications,
			ProjectInvitationRepository invitations, AuditLogger audit) {
		this.projects = projects;
		this.tasks = tasks;
		this.applications = applications;
		this.invitations = invitations;
		this.audit = audit;
	}

	@ApplicationModuleListener
	void on(AccountDeleted event) {
		UUID userId = event.userId();
		tasks.unassignAll(userId);
		applications.deleteByApplicantId(userId);
		invitations.deleteAllOf(userId);
		for (Project project : projects.findAllByMember(userId)) {
			if (project.memberCount() == 1) {
				projects.delete(project);
				audit.record(null, "PROJECT_DELETED_WITH_ACCOUNT", "PROJECT", project.getId(), ClientInfo.unknown());
				continue;
			}
			if (project.isOwner(userId)) {
				successor(project, userId).ifPresent(next -> {
					project.transferOwnership(next.getUserId());
					audit.record(null, "PROJECT_OWNERSHIP_TRANSFERRED", "PROJECT", project.getId(),
							ClientInfo.unknown(), "compte supprimé, nouveau responsable " + next.getUserId());
				});
			}
			project.removeMember(userId);
		}
	}

	private static Optional<ProjectMember> successor(Project project, UUID leavingId) {
		return project.getMembers()
			.stream()
			.filter(m -> !m.getUserId().equals(leavingId))
			.min(Comparator.comparing((ProjectMember m) -> m.getRole() == MemberRole.MAINTAINER ? 0 : 1)
				.thenComparing(ProjectMember::getJoinedAt));
	}

}
