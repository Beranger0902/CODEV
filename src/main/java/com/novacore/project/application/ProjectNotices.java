package com.novacore.project.application;

import java.util.List;
import java.util.UUID;

import com.novacore.project.domain.Project;
import com.novacore.project.domain.ProjectMember;
import com.novacore.project.domain.ProjectStatus;

/** Destinataires et libellés des notifications liées aux projets. */
final class ProjectNotices {

	private ProjectNotices() {
	}

	static List<UUID> members(Project project) {
		return project.getMembers().stream().map(ProjectMember::getUserId).toList();
	}

	static List<UUID> managers(Project project) {
		return project.getMembers().stream().filter(m -> m.getRole().canManage()).map(ProjectMember::getUserId).toList();
	}

	static String statusLabel(ProjectStatus status) {
		return switch (status) {
			case DRAFT -> "brouillon";
			case RECRUITING -> "recrutement";
			case IN_PROGRESS -> "en cours";
			case COMPLETED -> "terminé";
			case ARCHIVED -> "archivé";
		};
	}

}
