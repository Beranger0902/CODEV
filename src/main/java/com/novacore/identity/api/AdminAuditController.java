package com.novacore.identity.api;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.novacore.identity.AccountSummary;
import com.novacore.identity.Accounts;
import com.novacore.shared.audit.AuditJournal;
import com.novacore.shared.audit.AuditJournal.AuditFilter;
import com.novacore.shared.audit.AuditRecord;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Journal d'audit consultable (ADMIN, catalogue §18) : opérations sensibles de comptes, de modération, de
 * projets et de communautés, avec leur auteur. Placé ici pour résoudre les auteurs sans créer de dépendance
 * du module d'administration vers les comptes.
 */
@RestController
@RequestMapping("/api/v1/admin/audit")
@Tag(name = "Administration — journal d'audit")
class AdminAuditController {

	private final AuditJournal journal;

	private final Accounts accounts;

	AdminAuditController(AuditJournal journal, Accounts accounts) {
		this.journal = journal;
		this.accounts = accounts;
	}

	@Operation(summary = "Consulter le journal d'audit, du plus récent au plus ancien",
			description = "`action` filtre par préfixe (ex. `MODERATION_`) ; `from` inclus, `to` exclu (ISO-8601).")
	@GetMapping
	Page<AuditView> search(@RequestParam(required = false) UUID actorId, @RequestParam(required = false) String action,
			@RequestParam(required = false) String targetType, @RequestParam(required = false) UUID targetId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
			@PageableDefault(size = 50) Pageable pageable) {
		Map<UUID, ActorView> actors = new HashMap<>();
		return journal.search(new AuditFilter(actorId, action, targetType, targetId, from, to), pageable)
			.map(r -> toView(r, actors));
	}

	@Operation(summary = "Actions présentes dans le journal (pour le filtre)")
	@GetMapping("/actions")
	List<String> actions() {
		return journal.actions();
	}

	private AuditView toView(AuditRecord r, Map<UUID, ActorView> actors) {
		ActorView actor = r.actorId() == null ? null : actors.computeIfAbsent(r.actorId(),
				id -> accounts.findById(id)
					.map((AccountSummary a) -> new ActorView(a.id(), a.username(), a.displayName()))
					.orElse(new ActorView(id, null, "Compte supprimé")));
		return new AuditView(r.id(), r.occurredAt(), actor, r.action(), r.targetType(), r.targetId(), r.ipAddress(),
				r.details());
	}

	/** {@code actor} nul : action du système (tâche planifiée, nettoyage…). */
	record AuditView(UUID id, Instant occurredAt, ActorView actor, String action, String targetType, UUID targetId,
			String ipAddress, String details) {
	}

	record ActorView(UUID id, String username, String displayName) {
	}

}
