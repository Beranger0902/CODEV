package com.novacore.identity.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface UserSessionRepository extends JpaRepository<UserSession, UUID> {

	Optional<UserSession> findByRefreshTokenHash(String refreshTokenHash);

	Optional<UserSession> findByPreviousTokenHash(String previousTokenHash);

	List<UserSession> findByUserIdAndRevokedAtIsNullAndExpiresAtAfterOrderByLastUsedAtDesc(UUID userId, Instant now);

	@Modifying
	@Query("update UserSession s set s.revokedAt = :now where s.userId = :userId and s.revokedAt is null")
	int revokeAll(UUID userId, Instant now);

	@Modifying
	@Query("""
			update UserSession s set s.revokedAt = :now
			where s.userId = :userId and s.id <> :keptSessionId and s.revokedAt is null""")
	int revokeAllExcept(UUID userId, UUID keptSessionId, Instant now);

	/**
	 * Contrôle à chaque requête authentifiée : la session du jeton est-elle toujours ouverte, et le compte
	 * actif ? C'est ce qui rend immédiats une déconnexion, une suspension ou un retrait de rôle.
	 */
	@Query("""
			select count(s) > 0 from UserSession s, UserAccount u
			where s.id = :sessionId and u.id = s.userId and s.revokedAt is null and s.expiresAt > :now
			  and u.status = com.novacore.identity.domain.AccountStatus.ACTIVE""")
	boolean isUsable(UUID sessionId, Instant now);

	@Modifying
	@Query("delete from UserSession s where s.userId = :userId")
	int deleteAllOf(UUID userId);

}
