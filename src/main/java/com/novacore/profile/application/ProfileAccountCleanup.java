package com.novacore.profile.application;

import com.novacore.identity.AccountDeleted;
import com.novacore.profile.domain.ProfileRepository;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Compte supprimé : le profil et tout ce qui en dépend (compétences, liens, parcours, portfolio, photo)
 * sont effacés.
 * L'écoute est rejouée par le registre d'événements en cas d'échec.
 */
@Component
class ProfileAccountCleanup {

	private final ProfileRepository profiles;

	private final AvatarService avatars;

	ProfileAccountCleanup(ProfileRepository profiles, AvatarService avatars) {
		this.profiles = profiles;
		this.avatars = avatars;
	}

	@ApplicationModuleListener
	void on(AccountDeleted event) {
		// Portfolio, formation, expériences et certifications partent avec le profil (clés étrangères en
		// cascade) ; la photo est retirée du stockage une fois la suppression validée.
		profiles.findByUserId(event.userId()).ifPresent(profile -> {
			avatars.deleteFor(profile);
			profiles.delete(profile);
		});
	}

}
