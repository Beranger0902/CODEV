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

	void emailChangeConfirmation(UserAccount user, String newEmail, String token) {
		mailService.send(new OutgoingMail(newEmail, "NovaCore - Confirmez votre nouvelle adresse", """
				Bonjour %s,

				Pour utiliser cette adresse avec votre compte NovaCore, ouvrez ce lien :
				%s/confirm-email-change?token=%s

				Ce lien expire dans %d heures. Si vous n'êtes pas à l'origine de cette demande, ignorez cet e-mail.
				""".formatted(user.getDisplayName(), frontendUrl, token,
				identityProperties.verificationTokenTtl().toHours())));
	}

	/** Envoyé à une adresse déjà inscrite : on ne révèle pas son existence au demandeur. */
	void emailChangeConflict(UserAccount owner) {
		send(owner, "Tentative d'utilisation de votre adresse", """
				Bonjour %s,

				Quelqu'un a tenté d'associer votre adresse e-mail à un autre compte NovaCore. Cette demande a été
				ignorée : votre compte n'est pas concerné. Si vous avez un doute, changez votre mot de passe :
				%s/forgot-password
				""".formatted(owner.getDisplayName(), frontendUrl));
	}

	void emailChanged(UserAccount user, String previousEmail) {
		mailService.send(new OutgoingMail(previousEmail, "NovaCore - Adresse e-mail modifiée", """
				Bonjour %s,

				L'adresse e-mail de votre compte NovaCore a été remplacée par une nouvelle adresse.
				Si vous n'êtes pas à l'origine de ce changement, contactez-nous immédiatement en répondant à cet e-mail.
				""".formatted(user.getDisplayName())));
	}

	void accountDeactivated(UserAccount user) {
		send(user, "Votre compte est désactivé", """
				Bonjour %s,

				Votre compte est désactivé : votre profil n'est plus visible et vos sessions sont fermées.
				Pour le réactiver, il suffit de vous reconnecter :
				%s/login
				""".formatted(user.getDisplayName(), frontendUrl));
	}

	void deletionScheduled(UserAccount user) {
		send(user, "Suppression de votre compte programmée", """
				Bonjour %s,

				Votre compte sera définitivement supprimé le %s. D'ici là, il est désactivé.
				Pour annuler la suppression, reconnectez-vous avant cette date :
				%s/login

				Après la suppression, vos données de profil seront effacées. Vos questions et réponses publiques
				resteront visibles, sans votre nom.
				""".formatted(user.getDisplayName(), formatDate(user.getDeletionScheduledAt()), frontendUrl));
	}

	void deletionCancelled(UserAccount user) {
		send(user, "Suppression de votre compte annulée", """
				Bonjour %s,

				Vous vous êtes reconnecté : la suppression de votre compte est annulée et il est de nouveau actif.
				""".formatted(user.getDisplayName()));
	}

	/** Envoyé juste avant l'anonymisation, à l'adresse encore connue. */
	void accountDeleted(UserAccount user) {
		send(user, "Votre compte a été supprimé", """
				Bonjour %s,

				Comme vous l'avez demandé, votre compte NovaCore est maintenant supprimé.
				Merci d'avoir fait partie de la communauté.
				""".formatted(user.getDisplayName()));
	}

	/** Date lisible pour les messages : la plateforme couvre plusieurs fuseaux, on l'exprime en UTC. */
	static String formatDate(Instant instant) {
		return DATE_FORMAT.format(instant) + " (UTC)";
	}

	private void send(UserAccount user, String subject, String body) {
		mailService.send(new OutgoingMail(user.getEmail(), "NovaCore - " + subject, body));
	}

}
