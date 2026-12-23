package com.novacore.project.domain;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProjectRepository extends JpaRepository<Project, UUID> {

	/**
	 * Projets publics pour la découverte, avec filtres optionnels (statut, domaine, technologie, texte).
	 * La technologie correspond à la pile du projet ou aux compétences demandées par l'un de ses rôles.
	 * Un paramètre nul désactive le filtre correspondant ; pour le texte, c'est la chaîne vide
	 * (un null serait typé {@code bytea} par PostgreSQL dans {@code lower()}).
	 */
	@Query("""
			select distinct p from Project p
			where p.visibility = com.novacore.project.domain.ProjectVisibility.PUBLIC and p.moderationHidden = false
			  and (:status is null or p.status = :status)
			  and (:domainId is null or :domainId member of p.domainIds)
			  and (:technologyId is null or :technologyId member of p.technologyIds
			       or exists (select r.id from Project p2 join p2.roles r
			                  where p2 = p and :technologyId member of r.requiredTechnologyIds))
			  and (:term = '' or lower(p.name) like lower(concat('%', :term, '%'))
			       or lower(p.description) like lower(concat('%', :term, '%')))""")
	Page<Project> discover(ProjectStatus status, UUID domainId, UUID technologyId, String term, Pageable pageable);

	@Query("select p from Project p join p.members m where m.userId = :userId")
	Page<Project> findByMember(UUID userId, Pageable pageable);

	@Query("select p from Project p join p.members m where m.userId = :userId")
	List<Project> findAllByMember(UUID userId);

}
