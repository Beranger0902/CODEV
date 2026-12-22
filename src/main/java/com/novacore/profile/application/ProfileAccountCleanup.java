package com.novacore.profile.application;

import com.novacore.identity.AccountDeleted;
import com.novacore.profile.domain.ProfileRepository;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Compte supprimé : le profil et tout ce qui en dépend (compétences, liens, portfolio) sont effacés.
 * L'écoute est rejouée par le registre d'événements en cas d'échec.
 */
@Component
class ProfileAccountCleanup {

	private final ProfileRepository profiles;

	ProfileAccountCleanup(ProfileRepository profiles) {
		this.profiles = profiles;
	}

	@ApplicationModuleListener
	void on(AccountDeleted event) {
		// Les réalisations du portfolio partent avec le profil (clé étrangère en cascade).
		profiles.findByUserId(event.userId()).ifPresent(profiles::delete);
	}

}
