package com.novacore.identity.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

	Optional<UserAccount> findByEmail(String email);

	Optional<UserAccount> findByUsername(String username);

	boolean existsByUsername(String username);

	boolean existsByEmail(String email);

	/** Comptes dont la suppression programmée est arrivée à échéance. */
	@Query("""
			select u from UserAccount u
			where u.status = com.novacore.identity.domain.AccountStatus.DEACTIVATED
			  and u.deletionScheduledAt <= :now""")
	List<UserAccount> findDueDeletions(Instant now);

	@Query("""
			select count(u) from UserAccount u join u.roles r
			where r = com.novacore.identity.domain.Role.ADMIN
			  and u.status = com.novacore.identity.domain.AccountStatus.ACTIVE""")
	long countActiveAdmins();

	@Query("""
			select u.id from UserAccount u
			where u.status = com.novacore.identity.domain.AccountStatus.ACTIVE
			  and (lower(u.username) like lower(concat('%', :term, '%'))
			       or lower(u.displayName) like lower(concat('%', :term, '%')))
			order by u.username""")
	List<UUID> searchActiveIds(String term, Pageable pageable);

	@Query("""
			select u.id from UserAccount u
			where u.status in (com.novacore.identity.domain.AccountStatus.SUSPENDED,
			                   com.novacore.identity.domain.AccountStatus.DEACTIVATED)""")
	Set<UUID> findUnavailableIds();

	/** Recherche d'administration ; un filtre nul (ou un texte vide) est ignoré. */
	@Query("""
			select u from UserAccount u
			where (:status is null or u.status = :status)
			  and (:role is null or :role member of u.roles)
			  and (:term = '' or lower(u.email) like lower(concat('%', :term, '%'))
			       or lower(u.username) like lower(concat('%', :term, '%'))
			       or lower(u.displayName) like lower(concat('%', :term, '%')))""")
	Page<UserAccount> search(AccountStatus status, Role role, String term, Pageable pageable);

}
