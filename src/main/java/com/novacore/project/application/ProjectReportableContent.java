package com.novacore.project.application;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.novacore.moderation.ContentSnapshot;
import com.novacore.moderation.RemovalOutcome;
import com.novacore.moderation.ReportTargetType;
import com.novacore.moderation.ReportableContent;
import com.novacore.project.domain.Project;
import com.novacore.project.domain.ProjectRepository;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rend les projets signalables. Le retrait est un masquage réversible : l'équipe garde son espace de
 * travail, mais le projet disparaît pour tous les autres et ne peut plus être republié par elle.
 */
@Component
@Transactional
class ProjectReportableContent implements ReportableContent {

	private static final int EXCERPT = 400;

	private final ProjectRepository projects;

	private final AuditLogger audit;

	ProjectReportableContent(ProjectRepository projects, AuditLogger audit) {
		this.projects = projects;
		this.audit = audit;
	}

	@Override
	public Set<ReportTargetType> supportedTypes() {
		return Set.of(ReportTargetType.PROJECT);
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<ContentSnapshot> find(ReportTargetType type, UUID id) {
		return projects.findById(id).map(p -> {
			String text = p.getDescription() != null ? p.getDescription() : p.getProblem();
			String excerpt = text == null || text.length() <= EXCERPT ? text : text.substring(0, EXCERPT) + "…";
			boolean hidden = p.isHiddenByModeration();
			return new ContentSnapshot(p.getOwnerId(), p.getName(), excerpt, hidden, !hidden, hidden);
		});
	}

	@Override
	public RemovalOutcome remove(ReportTargetType type, UUID id, UUID moderatorId, ClientInfo client) {
		Project project = load(id);
		project.hideByModeration();
		audit.record(moderatorId, "PROJECT_HIDDEN_BY_MODERATION", "PROJECT", id, client);
		return RemovalOutcome.HIDDEN;
	}

	@Override
	public void restore(ReportTargetType type, UUID id, UUID moderatorId, ClientInfo client) {
		Project project = load(id);
		project.restoreFromModeration();
		audit.record(moderatorId, "PROJECT_RESTORED_BY_MODERATION", "PROJECT", id, client);
	}

	private Project load(UUID id) {
		return projects.findById(id)
			.orElseThrow(() -> ApiException.notFound("PROJECT_NOT_FOUND", "Projet introuvable."));
	}

}
