package com.novacore.shared.web;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Compteurs à fenêtre fixe, en mémoire. Suffisant pour une instance unique ; avec plusieurs instances,
 * il faudra un stockage partagé (Redis, prévu par le stack technique).
 */
final class FixedWindowRateLimiter {

	/** Au-delà, les fenêtres expirées sont purgées pour borner la mémoire. */
	private static final int SWEEP_THRESHOLD = 10_000;

	private final ConcurrentMap<String, Window> windows = new ConcurrentHashMap<>();

	private final Clock clock;

	FixedWindowRateLimiter(Clock clock) {
		this.clock = clock;
	}

	/**
	 * Compte une requête pour {@code key}.
	 *
	 * @return 0 si elle est acceptée, sinon le nombre de secondes avant la prochaine fenêtre
	 */
	long tryAcquire(String key, int limit, Duration window) {
		long now = clock.millis();
		long length = window.toMillis();
		if (windows.size() > SWEEP_THRESHOLD) {
			windows.values().removeIf(w -> now - w.start >= w.length);
		}
		Window current = windows.compute(key, (k, w) -> {
			if (w == null || now - w.start >= w.length) {
				return new Window(now, length, 1);
			}
			return new Window(w.start, w.length, w.count + 1);
		});
		if (current.count <= limit) {
			return 0;
		}
		return Math.max(1, (current.start + current.length - now + 999) / 1000);
	}

	private record Window(long start, long length, int count) {
	}

}
