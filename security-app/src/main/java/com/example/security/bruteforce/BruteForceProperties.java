package com.example.security.bruteforce;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * An email is blocked for {@code blockDuration} after {@code maxFailures} failed logins in a row. Failures older than
 * {@code blockDuration} no longer count, so the limit is 3 failures within 5 minutes with the defaults.
 */
@ConfigurationProperties("app.brute-force")
public record BruteForceProperties(int maxFailures, Duration blockDuration) {

	public BruteForceProperties {
		if (maxFailures < 1) {
			throw new IllegalArgumentException("app.brute-force.max-failures must be at least 1");
		}
		if (blockDuration == null || blockDuration.isNegative() || blockDuration.isZero()) {
			throw new IllegalArgumentException("app.brute-force.block-duration must be positive");
		}
	}
}
