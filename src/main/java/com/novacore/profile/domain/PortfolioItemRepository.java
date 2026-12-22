package com.novacore.profile.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PortfolioItemRepository extends JpaRepository<PortfolioItem, UUID> {

	List<PortfolioItem> findByProfileIdOrderByDisplayOrderAscCreatedAtAsc(UUID profileId);

	Optional<PortfolioItem> findByIdAndProfileId(UUID id, UUID profileId);

	long countByProfileId(UUID profileId);

}
