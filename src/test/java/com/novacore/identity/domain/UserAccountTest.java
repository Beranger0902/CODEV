package com.novacore.identity.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserAccountTest {

	private final Instant now = Instant.parse("2026-11-10T10:00:00Z");

	private UserAccount newAccount() {
		return UserAccount.register("ada@example.com", "ada", "Ada", "{bcrypt}hash", "2026-10", now);
	}

	@Test
	void newAccountIsPendingMember() {
		UserAccount user = newAccount();

		assertThat(user.getStatus()).isEqualTo(AccountStatus.PENDING_VERIFICATION);
		assertThat(user.getRoles()).containsExactly(Role.MEMBER);
	}

	@Test
	void verifyingEmailActivatesAccount() {
		UserAccount user = newAccount();

		user.verifyEmail(now);

		assertThat(user.getStatus()).isEqualTo(AccountStatus.ACTIVE);
		assertThat(user.getEmailVerifiedAt()).isEqualTo(now);
	}

	@Test
	void locksAfterMaxFailedAttemptsThenUnlocksAfterDuration() {
		UserAccount user = newAccount();
		Duration lock = Duration.ofMinutes(15);

		for (int i = 0; i < 4; i++) {
			user.recordFailedLogin(now, 5, lock);
		}
		assertThat(user.isLocked(now)).isFalse();

		user.recordFailedLogin(now, 5, lock);
		assertThat(user.isLocked(now)).isTrue();
		assertThat(user.isLocked(now.plus(lock).plusSeconds(1))).isFalse();
	}

	@Test
	void successfulLoginResetsFailures() {
		UserAccount user = newAccount();
		Duration lock = Duration.ofMinutes(15);
		for (int i = 0; i < 4; i++) {
			user.recordFailedLogin(now, 5, lock);
		}

		user.recordSuccessfulLogin();
		user.recordFailedLogin(now, 5, lock);

		assertThat(user.isLocked(now)).isFalse();
	}


	@Test
	void temporarySuspensionEndsByItself() {
		UserAccount user = newAccount();
		user.verifyEmail(now);
		Instant until = now.plus(Duration.ofDays(7));

		user.suspend(until, "Spam répété");
		assertThat(user.getStatus()).isEqualTo(AccountStatus.SUSPENDED);
		assertThat(user.liftExpiredSuspension(now.plus(Duration.ofDays(6)))).isFalse();
		assertThat(user.getStatus()).isEqualTo(AccountStatus.SUSPENDED);

		assertThat(user.liftExpiredSuspension(until)).isTrue();
		assertThat(user.getStatus()).isEqualTo(AccountStatus.ACTIVE);
		assertThat(user.getSuspendedUntil()).isNull();
		assertThat(user.getSuspensionReason()).isNull();
	}

	@Test
	void indefiniteSuspensionNeedsReinstatement() {
		UserAccount user = newAccount();
		user.verifyEmail(now);

		user.suspend(null, "Usurpation d'identité");
		assertThat(user.liftExpiredSuspension(now.plus(Duration.ofDays(3650)))).isFalse();

		user.reinstate();
		assertThat(user.getStatus()).isEqualTo(AccountStatus.ACTIVE);
	}

	@Test
	void onlyActiveAccountsCanBeSuspended() {
		UserAccount pending = newAccount();

		assertThatThrownBy(() -> pending.suspend(null, "x"))
			.isInstanceOf(IllegalStateException.class);
	}


	@Test
	void deactivationIsUndoneByReactivation() {
		UserAccount user = newAccount();
		user.verifyEmail(now);

		user.deactivate(now);
		assertThat(user.getStatus()).isEqualTo(AccountStatus.DEACTIVATED);
		assertThat(user.getDeactivatedAt()).isEqualTo(now);

		user.reactivate();
		assertThat(user.getStatus()).isEqualTo(AccountStatus.ACTIVE);
		assertThat(user.getDeactivatedAt()).isNull();
	}

	@Test
	void scheduledDeletionIsDueAfterGracePeriodAndCancelledByReactivation() {
		UserAccount user = newAccount();
		user.verifyEmail(now);
		Instant deleteAt = now.plus(Duration.ofDays(30));

		user.scheduleDeletion(now, deleteAt);
		assertThat(user.getStatus()).isEqualTo(AccountStatus.DEACTIVATED);
		assertThat(user.isDeletionDue(deleteAt.minusSeconds(1))).isFalse();
		assertThat(user.isDeletionDue(deleteAt)).isTrue();

		user.reactivate();
		assertThat(user.getDeletionScheduledAt()).isNull();
		assertThat(user.isDeletionDue(deleteAt)).isFalse();
	}

	@Test
	void suspendedAccountCannotEscapeByDeactivating() {
		UserAccount user = newAccount();
		user.verifyEmail(now);
		user.suspend(null, "Spam");

		assertThatThrownBy(() -> user.deactivate(now)).isInstanceOf(IllegalStateException.class);
	}

	@Test
	void anonymizationErasesIdentityAndSpecialRoles() {
		UserAccount user = newAccount();
		user.verifyEmail(now);
		user.replaceRoles(Set.of(Role.MODERATOR));

		user.anonymize("deleted+x@deleted.invalid", "_deleted_abc", "{bcrypt}autre");

		assertThat(user.getStatus()).isEqualTo(AccountStatus.DELETED);
		assertThat(user.getEmail()).isEqualTo("deleted+x@deleted.invalid");
		assertThat(user.getUsername()).isEqualTo("_deleted_abc");
		assertThat(user.getDisplayName()).isEqualTo("Compte supprimé");
		assertThat(user.getRoles()).containsExactly(Role.MEMBER);
		assertThat(user.getEmailVerifiedAt()).isNull();
	}

	@Test
	void emailChangeAppliesOnlyThePendingAddress() {
		UserAccount user = newAccount();
		user.verifyEmail(now);
		assertThatThrownBy(() -> user.confirmEmailChange(now)).isInstanceOf(IllegalStateException.class);

		user.requestEmailChange("ada@new.example");
		assertThat(user.getEmail()).isEqualTo("ada@example.com");
		user.confirmEmailChange(now.plusSeconds(60));

		assertThat(user.getEmail()).isEqualTo("ada@new.example");
		assertThat(user.getPendingEmail()).isNull();
		assertThat(user.getEmailVerifiedAt()).isEqualTo(now.plusSeconds(60));
	}

	@Test
	void memberRoleIsAlwaysKept() {
		UserAccount user = newAccount();
		user.replaceRoles(Set.of(Role.ADMIN));
		assertThat(user.getRoles()).containsExactlyInAnyOrder(Role.MEMBER, Role.ADMIN);
		user.replaceRoles(Set.of());
		assertThat(user.getRoles()).containsExactly(Role.MEMBER);
	}

}
