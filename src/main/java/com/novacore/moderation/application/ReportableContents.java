package com.novacore.moderation.application;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.novacore.moderation.ContentSnapshot;
import com.novacore.moderation.ReportTargetType;
import com.novacore.moderation.ReportableContent;
import com.novacore.shared.error.ApiException;
import org.springframework.stereotype.Component;

/** Registre des modules de contenu signalables, indexé par type (un seul fournisseur par type). */
@Component
class ReportableContents {

	private final Map<ReportTargetType, ReportableContent> byType = new EnumMap<>(ReportTargetType.class);

	ReportableContents(List<ReportableContent> providers) {
		for (ReportableContent provider : providers) {
			for (ReportTargetType type : provider.supportedTypes()) {
				if (byType.putIfAbsent(type, provider) != null) {
					throw new IllegalStateException("Plusieurs fournisseurs de contenu pour le type " + type);
				}
			}
		}
	}

	ReportableContent provider(ReportTargetType type) {
		ReportableContent provider = byType.get(type);
		if (provider == null) {
			throw ApiException.badRequest("UNSUPPORTED_TARGET", "Ce type de contenu ne peut pas être signalé.");
		}
		return provider;
	}

	Optional<ContentSnapshot> find(ReportTargetType type, UUID id) {
		return provider(type).find(type, id);
	}

}
