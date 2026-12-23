package com.novacore.admin.application;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.novacore.admin.domain.Announcement;
import com.novacore.admin.domain.AnnouncementLevel;
import com.novacore.admin.domain.AnnouncementRepository;
import com.novacore.shared.audit.AuditLogger;
import com.novacore.shared.error.ApiException;
import com.novacore.shared.web.ClientInfo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Annonces de la plateforme : rédigées par les administrateurs, affichées à tous pendant leur période. */
@Service
@Transactional
public class AnnouncementService {

	private final AnnouncementRepository announcements;

	private final AuditLogger audit;

	private final Clock clock;

	AnnouncementService(AnnouncementRepository announcements, AuditLogger audit, Clock clock) {
		this.announcements = announcements;
		this.audit = audit;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<AnnouncementView> active() {
		Instant now = clock.instant();
		return announcements.findActive(now).stream().map(a -> view(a, now)).toList();
	}

	@Transactional(readOnly = true)
	public Page<AnnouncementView> all(Pageable pageable) {
		Instant now = clock.instant();
		return announcements.findAllByOrderByStartsAtDesc(pageable).map(a -> view(a, now));
	}

	public AnnouncementView create(UUID adminId, AnnouncementInput input, ClientInfo client) {
		Instant now = clock.instant();
		Instant startsAt = input.startsAt() == null ? now : input.startsAt();
		validate(input, startsAt);
		Announcement announcement = announcements.save(new Announcement(input.title().strip(), clean(input.body()),
				level(input.level()), startsAt, input.endsAt(), adminId, now));
		audit.record(adminId, "ANNOUNCEMENT_CREATED", "ANNOUNCEMENT", announcement.getId(), client,
				announcement.getTitle());
		return view(announcement, now);
	}

	public AnnouncementView update(UUID id, UUID adminId, AnnouncementInput input, ClientInfo client) {
		Announcement announcement = load(id);
		Instant now = clock.instant();
		Instant startsAt = input.startsAt() == null ? announcement.getStartsAt() : input.startsAt();
		validate(input, startsAt);
		announcement.update(input.title().strip(), clean(input.body()), level(input.level()), startsAt, input.endsAt(),
				now);
		audit.record(adminId, "ANNOUNCEMENT_UPDATED", "ANNOUNCEMENT", id, client, announcement.getTitle());
		return view(announcement, now);
	}

	/** Met fin à la diffusion (l'annonce reste dans l'historique). */
	public AnnouncementView end(UUID id, UUID adminId, ClientInfo client) {
		Announcement announcement = load(id);
		Instant now = clock.instant();
		announcement.end(now);
		audit.record(adminId, "ANNOUNCEMENT_ENDED", "ANNOUNCEMENT", id, client);
		return view(announcement, now);
	}

	public void delete(UUID id, UUID adminId, ClientInfo client) {
		announcements.delete(load(id));
		audit.record(adminId, "ANNOUNCEMENT_DELETED", "ANNOUNCEMENT", id, client);
	}

	private Announcement load(UUID id) {
		return announcements.findById(id)
			.orElseThrow(() -> ApiException.notFound("ANNOUNCEMENT_NOT_FOUND", "Annonce introuvable."));
	}

	private static void validate(AnnouncementInput input, Instant startsAt) {
		if (!StringUtils.hasText(input.title()) || input.title().strip().length() > 150) {
			throw ApiException.badRequest("INVALID_TITLE", "Le titre est obligatoire (150 caractères maximum).");
		}
		if (input.body() != null && input.body().strip().length() > 2000) {
			throw ApiException.badRequest("INVALID_BODY", "Le texte est trop long (2000 caractères maximum).");
		}
		if (input.endsAt() != null && !input.endsAt().isAfter(startsAt)) {
			throw ApiException.badRequest("INVALID_DATES", "La fin de diffusion doit suivre son début.");
		}
	}

	private static AnnouncementLevel level(String value) {
		if (!StringUtils.hasText(value)) {
			return AnnouncementLevel.INFO;
		}
		try {
			return AnnouncementLevel.valueOf(value.trim().toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException ex) {
			throw ApiException.badRequest("INVALID_LEVEL", "Niveau d'annonce invalide : " + value);
		}
	}

	private static String clean(String value) {
		return StringUtils.hasText(value) ? value.strip() : null;
	}

	private static AnnouncementView view(Announcement a, Instant now) {
		return new AnnouncementView(a.getId(), a.getTitle(), a.getBody(), a.getLevel().name(), a.getStartsAt(),
				a.getEndsAt(), a.isActive(now));
	}

	public record AnnouncementInput(String title, String body, String level, Instant startsAt, Instant endsAt) {
	}

	public record AnnouncementView(UUID id, String title, String body, String level, Instant startsAt, Instant endsAt,
			boolean active) {
	}

}
