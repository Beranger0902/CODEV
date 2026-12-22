package com.novacore.qa;

import java.util.UUID;

/** Point d'entrée « entraide » pour les autres modules : activité Q&R d'un membre (badges du profil). */
public interface QaActivity {

	QaStats statsOf(UUID userId);

	/**
	 * @param acceptedAnswers réponses choisies comme solution par l'auteur de la question
	 */
	record QaStats(long questions, long answers, long acceptedAnswers) {
	}

}
