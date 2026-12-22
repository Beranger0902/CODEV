package com.novacore.profile.api;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.novacore.profile.application.ProfileViews.ProfileDetail;
import org.springframework.web.util.HtmlUtils;

/**
 * Page HTML imprimable d'un profil (catalogue §2 : export ou impression). Le navigateur l'imprime ou
 * l'enregistre en PDF. Tout contenu saisi par le membre est échappé ; la page ne charge aucun script.
 */
final class ProfilePrintPage {

	private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.FRENCH);

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH);

	private ProfilePrintPage() {
	}

	static String render(ProfileDetail p, LocalDate today) {
		StringBuilder html = new StringBuilder(4096);
		html.append("<!doctype html><html lang=\"fr\"><head><meta charset=\"utf-8\">")
			.append("<title>").append(e(p.displayName())).append(" — profil CODEV</title>")
			.append("<style>")
			.append("body{font-family:system-ui,-apple-system,'Segoe UI',sans-serif;color:#1a1f2b;max-width:800px;")
			.append("margin:2rem auto;padding:0 1.2rem;line-height:1.45}")
			.append("header{display:flex;gap:1.2rem;align-items:center;border-bottom:2px solid #1a1f2b;padding-bottom:1rem}")
			.append("header img{width:96px;height:96px;border-radius:50%;object-fit:cover}")
			.append("h1{margin:0;font-size:1.7rem}h2{font-size:1.05rem;text-transform:uppercase;letter-spacing:.06em;")
			.append("border-bottom:1px solid #ccd;padding-bottom:.2rem;margin-top:1.6rem}")
			.append(".muted{color:#5b6475}.item{margin:.6rem 0}.item b{display:block}.tag{display:inline-block;")
			.append("border:1px solid #ccd;border-radius:4px;padding:0 .4rem;margin:.1rem .2rem .1rem 0;font-size:.85rem}")
			.append(".ok{color:#1d7a46;font-weight:600}footer{margin-top:2rem;font-size:.8rem;color:#5b6475;")
			.append("border-top:1px solid #ccd;padding-top:.6rem}@media print{body{margin:0}a{color:inherit}}")
			.append("</style></head><body>");

		html.append("<header>");
		if (p.avatarUrl() != null) {
			html.append("<img src=\"").append(e(p.avatarUrl())).append("\" alt=\"\">");
		}
		html.append("<div><h1>").append(e(p.displayName())).append("</h1><div class=\"muted\">@")
			.append(e(p.username())).append("</div>");
		if (p.headline() != null) {
			html.append("<div>").append(e(p.headline())).append("</div>");
		}
		if (p.location() != null && (p.location().city() != null || p.location().countryCode() != null)) {
			html.append("<div class=\"muted\">")
				.append(e(join(", ", p.location().city(), p.location().countryCode())))
				.append("</div>");
		}
		html.append("</div></header>");

		if (p.bio() != null) {
			html.append("<h2>À propos</h2><p>").append(multiline(p.bio())).append("</p>");
		}
		if (!p.skills().isEmpty()) {
			html.append("<h2>Compétences déclarées</h2><p>");
			p.skills().forEach(s -> html.append("<span class=\"tag\">").append(e(s.technology().name()))
				.append(" · ").append(e(level(s.level()))).append("</span>"));
			html.append("</p>");
		}
		section(html, "Expériences professionnelles", p.experiences(), x -> "<b>" + e(x.title()) + " — "
				+ e(x.organization()) + "</b><span class=\"muted\">" + period(x.startedOn(), x.endedOn(), "aujourd'hui")
				+ (x.location() != null ? " · " + e(x.location()) : "") + "</span>" + paragraph(x.description()));
		section(html, "Formation", p.education(), x -> "<b>" + e(x.school()) + "</b><span class=\"muted\">"
				+ e(join(" · ", x.degree(), x.fieldOfStudy(), period(x.startedOn(), x.endedOn(), "en cours")))
				+ "</span>" + paragraph(x.description()));
		section(html, "Contributions vérifiées sur CODEV", p.contributions(), x -> "<b>" + e(x.name())
				+ " <span class=\"ok\">✓ vérifiée</span></b><span class=\"muted\">" + e(role(x.role())) + " · "
				+ x.completedTasks() + " tâche(s) terminée(s)</span>");
		section(html, "Portfolio", p.portfolio(), x -> "<b>" + e(x.title())
				+ (x.verified() ? " <span class=\"ok\">✓ projet CODEV vérifié</span>" : "") + "</b>"
				+ paragraph(x.description())
				+ (x.repoUrl() != null ? "<div class=\"muted\">" + e(x.repoUrl()) + "</div>" : ""));
		section(html, "Certifications (déclarées)", p.certifications(), x -> "<b>" + e(x.name()) + "</b>"
				+ "<span class=\"muted\">" + e(x.issuer())
				+ (x.issuedOn() != null ? " · " + x.issuedOn().format(MONTH) : "")
				+ (x.expired() ? " · expirée" : "") + "</span>"
				+ (x.credentialUrl() != null ? "<div class=\"muted\">" + e(x.credentialUrl()) + "</div>" : ""));
		if (!p.badges().isEmpty()) {
			html.append("<h2>Badges communautaires</h2><p>");
			p.badges().forEach(b -> html.append("<span class=\"tag\" title=\"").append(e(b.criteria())).append("\">")
				.append(e(b.name())).append("</span>"));
			html.append("</p>");
		}
		section(html, "Liens", p.links(), x -> e(x.url()));

		html.append("<footer>Profil CODEV de @").append(e(p.username())).append(", généré le ")
			.append(today.format(DAY))
			.append(". Compétences et certifications déclarées par le membre ; contributions vérifiées par la ")
			.append("plateforme ; badges attribués selon des critères publics, sans valeur de certification.")
			.append("</footer></body></html>");
		return html.toString();
	}

	private static <T> void section(StringBuilder html, String title, List<T> items, Function<T, String> render) {
		if (items.isEmpty()) {
			return;
		}
		html.append("<h2>").append(e(title)).append("</h2>");
		items.forEach(item -> html.append("<div class=\"item\">").append(render.apply(item)).append("</div>"));
	}

	private static String period(LocalDate start, LocalDate end, String ongoing) {
		if (start == null) {
			return end == null ? "" : end.format(MONTH);
		}
		return start.format(MONTH) + " – " + (end == null ? ongoing : end.format(MONTH));
	}

	private static String paragraph(String text) {
		return text == null ? "" : "<div>" + multiline(text) + "</div>";
	}

	private static String multiline(String text) {
		return e(text).replace("\n", "<br>");
	}

	private static String join(String separator, String... parts) {
		return Arrays.stream(parts)
			.filter(s -> s != null && !s.isBlank())
			.collect(Collectors.joining(separator));
	}

	private static String level(String level) {
		return switch (level) {
			case "BEGINNER" -> "débutant";
			case "INTERMEDIATE" -> "intermédiaire";
			case "ADVANCED" -> "avancé";
			case "EXPERT" -> "expert";
			default -> level.toLowerCase(Locale.ROOT);
		};
	}

	private static String role(String role) {
		return switch (role) {
			case "OWNER" -> "Responsable";
			case "MAINTAINER" -> "Mainteneur";
			default -> "Contributeur";
		};
	}

	private static String e(String value) {
		return value == null ? "" : HtmlUtils.htmlEscape(value, "UTF-8");
	}

}
