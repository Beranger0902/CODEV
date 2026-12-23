package com.novacore.compliance.application;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.novacore.compliance.PersonalDataContributor;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.web.ClientInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Assemble l'export complet des données d'un membre (catalogue §21). */
@Service
public class PersonalDataExportService {

	private final List<PersonalDataContributor> contributors;

	private final AuditLogger audit;

	private final Clock clock;

	PersonalDataExportService(List<PersonalDataContributor> contributors, AuditLogger audit, Clock clock) {
		this.contributors = contributors.stream()
			.sorted(Comparator.comparingInt(PersonalDataContributor::order))
			.toList();
		this.audit = audit;
		this.clock = clock;
	}

	@Transactional
	public PersonalDataExport export(UUID userId, ClientInfo client) {
		Map<String, Object> sections = new LinkedHashMap<>();
		for (PersonalDataContributor contributor : contributors) {
			sections.put(contributor.section(), contributor.export(userId));
		}
		audit.record(userId, "PERSONAL_DATA_EXPORTED", "USER", userId, client);
		return new PersonalDataExport(userId, clock.instant(), FORMAT_NOTE, sections);
	}

	private static final String FORMAT_NOTE = "Export de vos données NovaCore (droit d'accès et de portabilité). "
			+ "Les dates sont en UTC (ISO-8601) ; les autres membres n'apparaissent que par leur identifiant.";

	public record PersonalDataExport(UUID userId, Instant generatedAt, String note, Map<String, Object> data) {
	}

}
