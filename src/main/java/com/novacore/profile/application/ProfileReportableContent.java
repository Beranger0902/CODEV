package com.novacore.profile.application;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.novacore.identity.Accounts;
import com.novacore.moderation.ContentSnapshot;
import com.novacore.moderation.RemovalOutcome;
import com.novacore.moderation.ReportTargetType;
import com.novacore.moderation.ReportableContent;
import com.novacore.profile.domain.Profile;
import com.novacore.profile.domain.ProfileRepository;
import com.novacore.shared.web.ClientInfo;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rend les profils signalables (identifiant ciblé = compte). Un profil ne se retire pas : la mesure
 * adaptée est la suspension du compte, qui masque aussi le profil public.
 */
@Component
@Transactional(readOnly = true)
class ProfileReportableContent implements ReportableContent {

	private final Accounts accounts;

	private final ProfileRepository profiles;

	ProfileReportableContent(Accounts accounts, ProfileRepository profiles) {
		this.accounts = accounts;
		this.profiles = profiles;
	}

	@Override
	public Set<ReportTargetType> supportedTypes() {
		return Set.of(ReportTargetType.PROFILE);
	}

	@Override
	public Optional<ContentSnapshot> find(ReportTargetType type, UUID userId) {
		return accounts.findById(userId).map(account -> {
			Optional<Profile> profile = profiles.findByUserId(userId);
			String headline = profile.map(Profile::getHeadline).orElse(null);
			String bio = profile.map(Profile::getBio).orElse(null);
			String excerpt = headline == null ? bio : bio == null ? headline : headline + "\n" + bio;
			return new ContentSnapshot(userId, account.displayName() + " (@" + account.username() + ")", excerpt,
					false, false, false);
		});
	}

	@Override
	public RemovalOutcome remove(ReportTargetType type, UUID id, UUID moderatorId, ClientInfo client) {
		throw new UnsupportedOperationException("Un profil ne se retire pas ; suspendez le compte.");
	}

}
