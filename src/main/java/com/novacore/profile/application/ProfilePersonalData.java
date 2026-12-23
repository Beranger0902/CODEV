package com.novacore.profile.application;

import java.util.UUID;

import com.novacore.compliance.PersonalDataContributor;
import org.springframework.stereotype.Component;

/** Export des données personnelles — profil complet (le même que {@code /me/profile/export}). */
@Component
class ProfilePersonalData implements PersonalDataContributor {

	private final ProfileService profiles;

	ProfilePersonalData(ProfileService profiles) {
		this.profiles = profiles;
	}

	@Override
	public String section() {
		return "profile";
	}

	@Override
	public int order() {
		return 20;
	}

	@Override
	public Object export(UUID userId) {
		return profiles.getOwn(userId);
	}

}
