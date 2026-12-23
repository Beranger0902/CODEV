package com.novacore.profile.domain;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProfileRepository extends JpaRepository<Profile, UUID> {

	Optional<Profile> findByUserId(UUID userId);

	/**
	 * Recherche de profils (catalogue §8). Seuls les profils publics, ou réservés aux membres pour un visiteur
	 * connecté, sont candidats. Un filtre nul est ignoré ; pour les listes, un drapeau indique si elles
	 * s'appliquent (une liste vide n'est pas acceptée par {@code in}).
	 * <ul>
	 * <li>compétences : le profil doit les avoir <em>toutes</em>, au niveau demandé ou au-dessus ;</li>
	 * <li>texte : titre, présentation, ou compte dont le nom correspond ({@code nameMatches}).</li>
	 * </ul>
	 */
	@Query("""
			select p from Profile p
			where (p.visibility = com.novacore.profile.domain.Visibility.PUBLIC
			       or (:member = true and p.visibility = com.novacore.profile.domain.Visibility.MEMBERS_ONLY))
			  and p.userId not in :excluded
			  and (:skillCount = 0 or :skillCount = (
			       select count(distinct s.technologyId) from Profile p2 join p2.skills s
			       where p2 = p and s.technologyId in :skillIds and s.level in :levels))
			  and (:filterAvailability = false or p.availability in :availabilities)
			  and (:experienceLevel is null or p.experienceLevel = :experienceLevel)
			  and (:country is null or (p.countryCode = :country and p.locationVisible = true))
			  and (:mentoring = false or p.openToMentoring = true)
			  and (:domainId is null or :domainId member of p.domainIds)
			  and (:term = '' or lower(p.headline) like lower(concat('%', :term, '%'))
			       or lower(p.bio) like lower(concat('%', :term, '%'))
			       or p.userId in :nameMatches)
			order by p.updatedAt desc""")
	Page<Profile> search(boolean member, Collection<UUID> excluded, long skillCount, Collection<UUID> skillIds,
			Collection<SkillLevel> levels, boolean filterAvailability, Collection<Availability> availabilities,
			ExperienceLevel experienceLevel, String country, boolean mentoring, UUID domainId, String term,
			Collection<UUID> nameMatches, Pageable pageable);

}
