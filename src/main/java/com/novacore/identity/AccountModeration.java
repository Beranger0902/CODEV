package com.novacore.identity;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.novacore.shared.web.ClientInfo;

/**
 * Sanctions sur les comptes, pour le module de modération. Les règles de hiérarchie sont appliquées ici :
 * personne ne se sanctionne soi-même, un administrateur ne peut pas être suspendu, seul un administrateur
 * peut suspendre un modérateur.
 */
public interface AccountModeration {

	Optional<AccountStanding> standing(UUID userId);

	/**
	 * Suspend le compte et ferme toutes ses sessions ; le titulaire est prévenu par e-mail.
	 *
	 * @param until fin de la suspension, null pour une suspension sans échéance
	 */
	AccountStanding suspend(UUID userId, UUID actorId, boolean actorIsAdmin, Instant until, String reason,
			ClientInfo client);

	AccountStanding reinstate(UUID userId, UUID actorId, ClientInfo client);

	/** Avertissement envoyé par e-mail au titulaire du compte, sans autre effet. */
	void warn(UUID userId, UUID actorId, String message, ClientInfo client);

}
