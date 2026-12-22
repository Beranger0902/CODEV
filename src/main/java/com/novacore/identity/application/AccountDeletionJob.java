package com.novacore.identity.application;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Anonymise régulièrement les comptes dont le délai de grâce avant suppression est écoulé. */
@Component
class AccountDeletionJob {

	private final AccountLifecycleService lifecycle;

	AccountDeletionJob(AccountLifecycleService lifecycle) {
		this.lifecycle = lifecycle;
	}

	@Scheduled(initialDelayString = "${novacore.identity.deletion-purge-initial-delay:PT1M}",
			fixedDelayString = "${novacore.identity.deletion-purge-interval:PT1H}")
	void purge() {
		lifecycle.purgeDueDeletions();
	}

}
