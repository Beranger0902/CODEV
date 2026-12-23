package com.novacore.compliance.application;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.novacore.shared.error.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/**
 * Textes légaux servis par l'API (fichiers Markdown dans {@code resources/legal}). La version est celle des
 * conditions acceptées à l'inscription : un changement de version se fait en même temps que celui des textes.
 */
@Service
public class LegalDocuments {

	private static final List<Entry> DOCUMENTS = List.of(
			new Entry("terms", "Conditions générales d'utilisation"),
			new Entry("privacy", "Politique de confidentialité"),
			new Entry("code-of-conduct", "Code de conduite"),
			new Entry("copyright", "Droits d'auteur et licences des contenus"));

	private final String version;

	private final Map<String, String> contents;

	LegalDocuments(@Value("${novacore.identity.terms-version}") String version) {
		this.version = version;
		this.contents = DOCUMENTS.stream().collect(Collectors.toMap(Entry::slug, e -> load(e.slug())));
	}

	public List<LegalSummary> list() {
		return DOCUMENTS.stream().map(e -> new LegalSummary(e.slug(), e.title(), version)).toList();
	}

	public LegalDocument get(String slug) {
		Entry entry = DOCUMENTS.stream()
			.filter(e -> e.slug().equals(slug))
			.findFirst()
			.orElseThrow(() -> ApiException.notFound("LEGAL_DOCUMENT_NOT_FOUND", "Document introuvable."));
		return new LegalDocument(entry.slug(), entry.title(), version, "markdown", contents.get(entry.slug()));
	}

	private static String load(String slug) {
		try {
			return new ClassPathResource("legal/" + slug + ".md").getContentAsString(StandardCharsets.UTF_8);
		}
		catch (IOException ex) {
			throw new UncheckedIOException("Texte légal manquant : legal/" + slug + ".md", ex);
		}
	}

	private record Entry(String slug, String title) {
	}

	public record LegalSummary(String slug, String title, String version) {
	}

	public record LegalDocument(String slug, String title, String version, String format, String content) {
	}

}
