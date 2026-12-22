package com.novacore.profile.domain;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface EducationRepository extends JpaRepository<Education, UUID> {

	List<Education> findByProfileIdOrderByDisplayOrderAsc(UUID profileId);

	/** La liste est remplacée en bloc par son titulaire. */
	@Modifying(flushAutomatically = true)
	@Query("delete from Education e where e.profileId = :profileId")
	int deleteAllOf(UUID profileId);

}
