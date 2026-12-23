package com.novacore.compliance.api;

import java.util.List;

import com.novacore.compliance.application.LegalDocuments;
import com.novacore.compliance.application.LegalDocuments.LegalDocument;
import com.novacore.compliance.application.LegalDocuments.LegalSummary;
import com.novacore.compliance.application.PersonalDataExportService;
import com.novacore.compliance.application.PersonalDataExportService.PersonalDataExport;
import com.novacore.shared.security.CurrentUser;
import com.novacore.shared.web.ClientInfo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Conformité")
class ComplianceController {

	private final LegalDocuments legal;

	private final PersonalDataExportService exports;

	ComplianceController(LegalDocuments legal, PersonalDataExportService exports) {
		this.legal = legal;
		this.exports = exports;
	}

	@Operation(summary = "Textes légaux disponibles (public)")
	@SecurityRequirements
	@GetMapping("/legal")
	List<LegalSummary> documents() {
		return legal.list();
	}

	@Operation(summary = "Lire un texte légal : terms, privacy, code-of-conduct, copyright (public, Markdown)")
	@SecurityRequirements
	@GetMapping("/legal/{slug}")
	LegalDocument document(@PathVariable String slug) {
		return legal.get(slug);
	}

	@Operation(summary = "Télécharger toutes ses données personnelles (fichier JSON)",
			description = "Compte, sessions, profil, publications, questions et réponses, projets, communautés, "
					+ "messages, notifications et signalements effectués.")
	@GetMapping("/me/data-export")
	ResponseEntity<PersonalDataExport> export(@AuthenticationPrincipal Jwt jwt, HttpServletRequest http) {
		PersonalDataExport export = exports.export(CurrentUser.id(jwt), ClientInfo.from(http));
		return ResponseEntity.ok()
			.header(HttpHeaders.CONTENT_DISPOSITION,
					ContentDisposition.attachment().filename("novacore-donnees.json").build().toString())
			.body(export);
	}

}
