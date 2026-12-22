package com.novacore.identity.application;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import com.novacore.identity.domain.UserAccount;
import com.novacore.notification.MailService;
import com.novacore.notification.OutgoingMail;
import com.novacore.shared.NovacoreProperties;
import org.springframework.stereotype.Component;

/**
 * Contenu des e-mails liés au compte. Les liens pointent vers le frontend,
 * qui appelle ensuite l'API avec le jeton.
 */
@Component
class IdentityMails {

	private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter
		.ofPattern("d MMMM yyyy 'à' HH'h'mm", Locale.FRENCH)
		.withZone(ZoneOffset.UTC);

	private final MailService mailService;

	private final String frontendUrl;

	private final IdentityProperties identityProperties;

	IdentityMails(MailService mailService, NovacoreProperties properties, IdentityProperties identityProperties) {
		this.mailService = mailService;
		this.frontendUrl = properties.frontendUrl();
		this.identityProperties = identityProperties;
	}

	void emailVerification(UserAccount user, String token) {
		send(user, "Confirmez votre adresse e-mail", """
				Bonjour %s,

				Bienvenue sur NovaCore ! Confirmez votre adresse e-mail en ouvrant ce lien :
				%s/verify-email?token=%s

				Ce lien expire dans %d heures. Si vous n'êtes pas à l'origine de cette inscription, ignorez cet e-mail.
				""".formatted(user.getDisplayName(), frontendUrl, token,
				identityProperties.verificationTokenTtl().toHours()));
	}

	void accountAlreadyExists(UserAccount user) {
		send(user, "Tentative d'inscription avec votre adresse", """
				Bonjour %s,

				Quelqu'un a tenté de créer un compte NovaCore avec cette adresse e-mail, qui est déjà inscrite.
				Si c'était vous, connectez-vous ou réinitialisez votre mot de passe :
				%s/forgot-password

				Sinon, vous pouvez ignorer cet e-mail.
				""".formatted(user.getDisplayName(), frontendUrl));
	}

	void passwordReset(UserAccount user, String token) {
		send(user, "Réinitialisation de votre mot de passe", """
				Bonjour %s,

				Pour choisir un nouveau mot de passe, ouvrez ce lien :
				%s/reset-password?token=%s

				Ce lien expire dans %d minutes et ne peut être utilisé qu'une fois.
				Si vous n'avez rien demandé, ignorez cet e-mail : votre mot de passe reste inchangé.
				""".formatted(user.getDisplayName(), frontendUrl, token,
				identityProperties.passwordResetTokenTtl().toMinutes()));
	}

	void passwordChanged(UserAccount user) {
		send(user, "Votre mot de passe a été modifié", """
				Bonjour %s,

				Le mot de passe de votre compte NovaCore vient d'être modifié. Les autres sessions ont été déconnectées.
				Si vous n'êtes pas à l'origine de ce changement, réinitialisez immédiatement votre mot de passe :
				%s/forgot-password
				""".formatted(user.getDisplayName(), frontendUrl));
	}

	void accountSuspended(UserAccount user) {
		String duration = user.getSuspendedUntil() != null
				? "jusqu'au " + formatDate(user.getSuspendedUntil()) : "sans date de fin, jusqu'à décision contraire";
		send(user, "Votre compte est suspendu", """
				Bonjour %s,

				Suite à une décision de modération, votre compte est suspendu %s.
				Motif : %s

				Pendant la suspension, vous ne pouvez plus vous connecter. Vos sessions ont été fermées.
				Pour contester cette décision, répondez à cet e-mail en expliquant votre situation.
				""".formatted(user.getDisplayName(), duration, user.getSuspensionReason()));
	}

	void accountReinstated(UserAccount user) {
		send(user, "Votre compte est rétabli", """
				Bonjour %s,

				La suspension de votre compte a été levée. Vous pouvez de nouveau vous connecter :
				%s/login
				""".formatted(user.getDisplayName(), frontendUrl));
	}

	void moderationWarning(UserAccount user, String message) {
		send(user, "Avertissement de la modération", """
				Bonjour %s,

				Un de vos contenus a été signalé et examiné par la modération.
				%s

				Merci de respecter les règles de la communauté. En cas de récidive, votre compte pourra être suspendu.
				""".formatted(user.getDisplayName(), message));
	}

	/** Date lisible pour les messages : la plateforme couvre plusieurs fuseaux, on l'exprime en UTC. */
	static String formatDate(Instant instant) {
		return DATE_FORMAT.format(instant) + " (UTC)";
	}

	private void send(UserAccount user, String subject, String body) {
		mailService.send(new OutgoingMail(user.getEmail(), "NovaCore - " + subject, body));
	}

}
