package com.example.secrets.secret;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Stores secrets and hands each one out once.
 *
 * <p>The link token is 32 random bytes (256 bits) in Base64url. Only its SHA-256 is stored, so the database alone is
 * not enough to open a link. Reading a secret is one {@code DELETE ... RETURNING} statement: when two requests open
 * the same link at once, PostgreSQL gives the row to one of them and the other gets nothing.
 */
@Service
public class SecretService {

	private static final Logger log = LoggerFactory.getLogger(SecretService.class);
	private static final int TOKEN_BYTES = 32;

	private final JdbcClient jdbc;
	private final SecretCipher cipher;
	private final Clock clock;
	private final SecretProperties properties;
	private final SecureRandom random = new SecureRandom();

	public SecretService(JdbcClient jdbc, SecretCipher cipher, Clock clock, SecretProperties properties) {
		this.jdbc = jdbc;
		this.cipher = cipher;
		this.clock = clock;
		this.properties = properties;
	}

	/** Stores the secret and returns the token for its link. The token is not stored and cannot be shown again. */
	public String create(String text, String createdBy) {
		byte[] tokenBytes = new byte[TOKEN_BYTES];
		random.nextBytes(tokenBytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
		byte[] tokenHash = sha256(token);

		SecretCipher.Encrypted encrypted = cipher.encrypt(text, tokenHash);
		Instant now = clock.instant();
		jdbc.sql("""
				INSERT INTO secret (token_hash, nonce, ciphertext, created_by, created_at, expires_at)
				VALUES (:tokenHash, :nonce, :ciphertext, :createdBy, :createdAt, :expiresAt)
				""")
				.param("tokenHash", tokenHash)
				.param("nonce", encrypted.nonce())
				.param("ciphertext", encrypted.ciphertext())
				.param("createdBy", createdBy)
				.param("createdAt", Timestamp.from(now))
				.param("expiresAt", Timestamp.from(now.plus(properties.timeToLive())))
				.update();
		log.info("{} created a secret that expires at {}", createdBy, now.plus(properties.timeToLive()));
		return token;
	}

	/** Whether the link can still be opened. Does not use up the secret. */
	public boolean isAvailable(String token) {
		if (!looksLikeToken(token)) {
			return false;
		}
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM secret WHERE token_hash = :tokenHash AND expires_at > :now)")
				.param("tokenHash", sha256(token))
				.param("now", Timestamp.from(clock.instant()))
				.query(Boolean.class)
				.single();
	}

	/** Returns the secret and deletes it in the same statement. Empty if it was already read, expired or never existed. */
	public Optional<String> take(String token, String readBy) {
		if (!looksLikeToken(token)) {
			return Optional.empty();
		}
		byte[] tokenHash = sha256(token);
		Optional<SecretCipher.Encrypted> row = jdbc.sql("""
				DELETE FROM secret WHERE token_hash = :tokenHash AND expires_at > :now
				RETURNING nonce, ciphertext
				""")
				.param("tokenHash", tokenHash)
				.param("now", Timestamp.from(clock.instant()))
				.query((rs, n) -> new SecretCipher.Encrypted(rs.getBytes("nonce"), rs.getBytes("ciphertext")))
				.optional();
		row.ifPresent(r -> log.info("{} opened a secret; it is deleted", readBy));
		return row.map(r -> cipher.decrypt(r, tokenHash));
	}

	@Scheduled(fixedDelayString = "${app.secrets.cleanup-interval:PT10M}")
	public void deleteExpired() {
		int deleted = jdbc.sql("DELETE FROM secret WHERE expires_at <= :now")
				.param("now", Timestamp.from(clock.instant()))
				.update();
		if (deleted > 0) {
			log.info("Deleted {} expired secrets that were never opened", deleted);
		}
	}

	private static boolean looksLikeToken(String token) {
		return token != null && token.length() == 43 && token.chars().allMatch(c ->
				(c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_');
	}

	static byte[] sha256(String token) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 is not available", ex);
		}
	}
}
