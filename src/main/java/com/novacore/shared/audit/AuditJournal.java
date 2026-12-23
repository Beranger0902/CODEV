package com.novacore.shared.audit;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Consultation du journal d'audit (réservée à l'administration, catalogue §18). */
@Service
@Transactional(readOnly = true)
public class AuditJournal {

	/** Bornes utilisées quand la période n'est pas précisée (un {@code Instant} nul n'est pas typé en JPQL). */
	private static final Instant BEGINNING = Instant.EPOCH;

	private static final Instant END = Instant.parse("9999-12-31T00:00:00Z");

	private final AuditEntryRepository entries;

	AuditJournal(AuditEntryRepository entries) {
		this.entries = entries;
	}

	public Page<AuditRecord> search(AuditFilter filter, Pageable pageable) {
		return entries.search(filter.actorId(), upper(filter.actionPrefix()), upper(filter.targetType()),
				filter.targetId(), filter.from() == null ? BEGINNING : filter.from(),
				filter.to() == null ? END : filter.to(), pageable);
	}

	/** Actions déjà rencontrées, pour proposer un filtre. */
	public List<String> actions() {
		return entries.distinctActions();
	}

	private static String upper(String value) {
		return StringUtils.hasText(value) ? value.trim().toUpperCase(Locale.ROOT) : "";
	}

	/** Tous les critères sont facultatifs ; {@code to} est exclu. */
	public record AuditFilter(UUID actorId, String actionPrefix, String targetType, UUID targetId, Instant from,
			Instant to) {
	}

}
