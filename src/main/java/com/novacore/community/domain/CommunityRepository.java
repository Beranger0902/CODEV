package com.novacore.community.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface CommunityRepository extends JpaRepository<Community, UUID> {

	Optional<Community> findBySlug(String slug);

	boolean existsBySlug(String slug);

	/**
	 * Répertoire : communautés non masquées, filtres facultatifs (un filtre nul est ignoré ; texte vide =
	 * pas de recherche). Les communautés privées y figurent : seules leurs publications sont réservées.
	 */
	@Query("""
			select c from Community c
			where c.hiddenByModeration = false
			  and (:kind is null or c.kind = :kind)
			  and (:technologyId is null or :technologyId member of c.technologyIds)
			  and (:domainId is null or :domainId member of c.domainIds)
			  and (:country = '' or c.countryCode = :country)
			  and (:parentId is null or c.parentId = :parentId)
			  and (:term = '' or lower(c.name) like lower(concat('%', :term, '%'))
			       or lower(c.description) like lower(concat('%', :term, '%'))
			       or lower(c.institution) like lower(concat('%', :term, '%')))""")
	Page<Community> directory(CommunityKind kind, UUID technologyId, UUID domainId, String country, UUID parentId,
			String term, Pageable pageable);

	List<Community> findByParentIdAndHiddenByModerationFalseOrderByNameAsc(UUID parentId);

	long countByOwnerId(UUID ownerId);

	@Modifying
	@Query(value = "update communities set member_count = member_count + :delta where id = :id", nativeQuery = true)
	void addMembers(UUID id, int delta);

	@Query(value = "select member_count from communities where id = :id", nativeQuery = true)
	int memberCountOf(UUID id);

}
