package com.novacore.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class FixedWindowRateLimiterTest {

	/** Horloge que le test fait avancer. */
	private static final class MutableClock extends Clock {

		private Instant now = Instant.parse("2026-12-22T12:00:00Z");

		void advance(Duration duration) {
			now = now.plus(duration);
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return now;
		}

	}

	private final MutableClock clock = new MutableClock();

	private final FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(clock);

	@Test
	void acceptsUpToTheLimitThenTellsWhenToRetry() {
		for (int i = 0; i < 3; i++) {
			assertThat(limiter.tryAcquire("login:1.2.3.4", 3, Duration.ofMinutes(1))).isZero();
		}
		clock.advance(Duration.ofSeconds(20));
		assertThat(limiter.tryAcquire("login:1.2.3.4", 3, Duration.ofMinutes(1))).isEqualTo(40);
	}

	@Test
	void aNewWindowResetsTheCounter() {
		for (int i = 0; i < 4; i++) {
			limiter.tryAcquire("register:1.2.3.4", 3, Duration.ofHours(1));
		}
		clock.advance(Duration.ofHours(1));
		assertThat(limiter.tryAcquire("register:1.2.3.4", 3, Duration.ofHours(1))).isZero();
	}

	@Test
	void keysAreCountedSeparately() {
		limiter.tryAcquire("login:1.1.1.1", 1, Duration.ofMinutes(1));
		assertThat(limiter.tryAcquire("login:1.1.1.1", 1, Duration.ofMinutes(1))).isPositive();
		assertThat(limiter.tryAcquire("login:2.2.2.2", 1, Duration.ofMinutes(1))).isZero();
		assertThat(limiter.tryAcquire("register:1.1.1.1", 1, Duration.ofMinutes(1))).isZero();
	}

}
