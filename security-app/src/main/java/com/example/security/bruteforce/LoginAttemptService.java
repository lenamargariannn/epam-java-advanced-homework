package com.example.security.bruteforce;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Counts failed logins per email in the {@code login_attempt} table. Keeping the count in PostgreSQL means a block
 * survives a restart and holds across several instances of the application.
 */
@Service
public class LoginAttemptService {

	private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);

	/*
	 * One statement, so two failures at the same moment cannot both read the old count: PostgreSQL locks the row for
	 * ON CONFLICT DO UPDATE. A failure older than the window starts a new count from 1. A block already in force keeps
	 * its end time, so a failure that raced past the block check does not extend it.
	 */
	private static final String RECORD_FAILURE = """
			INSERT INTO login_attempt (email, failed_count, last_failure_at, blocked_until)
			VALUES (:email, 1, :now, CASE WHEN 1 >= :maxFailures THEN CAST(:blockUntil AS TIMESTAMPTZ) END)
			ON CONFLICT (email) DO UPDATE SET
			    failed_count = CASE WHEN login_attempt.last_failure_at <= :windowStart THEN 1
			                        ELSE login_attempt.failed_count + 1 END,
			    last_failure_at = :now,
			    blocked_until = CASE
			        WHEN login_attempt.blocked_until > :now THEN login_attempt.blocked_until
			        WHEN (CASE WHEN login_attempt.last_failure_at <= :windowStart THEN 1
			                   ELSE login_attempt.failed_count + 1 END) >= :maxFailures THEN CAST(:blockUntil AS TIMESTAMPTZ)
			        END
			RETURNING blocked_until
			""";

	private final JdbcClient jdbc;
	private final Clock clock;
	private final BruteForceProperties properties;

	public LoginAttemptService(JdbcClient jdbc, Clock clock, BruteForceProperties properties) {
		this.jdbc = jdbc;
		this.clock = clock;
		this.properties = properties;
	}

	/** The end of the block on this email, if it is blocked now. */
	public Optional<Instant> blockedUntil(String email) {
		return jdbc.sql("SELECT blocked_until FROM login_attempt WHERE email = :email AND blocked_until > :now")
				.param("email", email)
				.param("now", Timestamp.from(clock.instant()))
				.query(Timestamp.class)
				.optional()
				.map(Timestamp::toInstant);
	}

	/** Records a failed login and returns the end of the block if this failure started one or one is in force. */
	public Optional<Instant> recordFailure(String email) {
		Instant now = clock.instant();
		Timestamp blockedUntil = jdbc.sql(RECORD_FAILURE)
				.param("email", email)
				.param("now", Timestamp.from(now))
				.param("windowStart", Timestamp.from(now.minus(properties.blockDuration())))
				.param("blockUntil", Timestamp.from(now.plus(properties.blockDuration())))
				.param("maxFailures", properties.maxFailures())
				.query(Timestamp.class)
				.optional()
				.orElse(null);
		if (blockedUntil == null || !blockedUntil.toInstant().isAfter(now)) {
			return Optional.empty();
		}
		log.warn("Blocked login for {} until {}", email, blockedUntil.toInstant());
		return Optional.of(blockedUntil.toInstant());
	}

	/** Clears the failure count after a successful login. */
	public void reset(String email) {
		jdbc.sql("DELETE FROM login_attempt WHERE email = :email").param("email", email).update();
	}

	public List<BlockedUser> blockedUsers() {
		return jdbc.sql("""
				SELECT email, failed_count, blocked_until FROM login_attempt
				WHERE blocked_until > :now ORDER BY blocked_until
				""")
				.param("now", Timestamp.from(clock.instant()))
				.query((rs, row) -> new BlockedUser(rs.getString("email"), rs.getInt("failed_count"),
						rs.getTimestamp("blocked_until").toInstant()))
				.list();
	}

	/**
	 * Deletes rows that no longer affect anything: no block in force and the last failure outside the window. Without
	 * this, logins with made-up emails would fill the table.
	 */
	@Scheduled(fixedDelayString = "${app.brute-force.cleanup-interval:PT1H}")
	public void deleteExpired() {
		Instant now = clock.instant();
		int deleted = jdbc.sql("""
				DELETE FROM login_attempt
				WHERE (blocked_until IS NULL OR blocked_until <= :now) AND last_failure_at <= :windowStart
				""")
				.param("now", Timestamp.from(now))
				.param("windowStart", Timestamp.from(now.minus(properties.blockDuration())))
				.update();
		if (deleted > 0) {
			log.info("Deleted {} expired login_attempt rows", deleted);
		}
	}
}
