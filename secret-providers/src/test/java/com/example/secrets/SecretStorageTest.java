package com.example.secrets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.secrets.secret.SecretService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** What is stored in PostgreSQL, and that a secret is handed out once even when the link is opened concurrently. */
class SecretStorageTest extends IntegrationTest {

	@Autowired
	SecretService secrets;

	@Test
	void databaseHoldsNeitherTheTextNorTheToken() throws Exception {
		String token = secrets.create("plain text secret", "alice@example.com");

		byte[] ciphertext = jdbc.sql("SELECT ciphertext FROM secret").query(byte[].class).single();
		byte[] storedHash = jdbc.sql("SELECT token_hash FROM secret").query(byte[].class).single();

		assertThat(new String(ciphertext, StandardCharsets.ISO_8859_1)).doesNotContain("plain text secret");
		assertThat(storedHash).isEqualTo(MessageDigest.getInstance("SHA-256")
			.digest(token.getBytes(StandardCharsets.US_ASCII)));
		assertThat(new String(storedHash, StandardCharsets.ISO_8859_1)).doesNotContain(token);
	}

	@Test
	void sameTextGetsDifferentTokensAndCiphertexts() {
		String first = secrets.create("same", "alice@example.com");
		String second = secrets.create("same", "alice@example.com");

		assertThat(first).isNotEqualTo(second);
		assertThat(jdbc.sql("SELECT count(DISTINCT ciphertext) FROM secret").query(Integer.class).single()).isEqualTo(2);
	}

	@Test
	void concurrentOpensHandTheSecretToExactlyOneRequest() throws Exception {
		String token = secrets.create("only once", "alice@example.com");
		int threads = 16;

		long winners;
		try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
			var tasks = IntStream.range(0, threads)
				.mapToObj(i -> (Callable<Optional<String>>) () -> secrets.take(token, "bob@example.com"))
				.toList();
			winners = 0;
			for (Future<Optional<String>> result : pool.invokeAll(tasks)) {
				if (result.get().isPresent()) {
					assertThat(result.get()).hasValue("only once");
					winners++;
				}
			}
		}
		assertThat(winners).isEqualTo(1);
	}

	@Test
	void ciphertextMovedToAnotherRowDoesNotDecrypt() {
		String victim = secrets.create("victim", "alice@example.com");
		String attacker = secrets.create("attacker", "alice@example.com");
		byte[] victimHash = hash(victim);
		byte[] attackerHash = hash(attacker);

		jdbc.sql("""
				UPDATE secret SET ciphertext = (SELECT ciphertext FROM secret WHERE token_hash = :victim),
				                  nonce = (SELECT nonce FROM secret WHERE token_hash = :victim)
				WHERE token_hash = :attacker
				""").param("victim", victimHash).param("attacker", attackerHash).update();

		assertThatThrownBy(() -> secrets.take(attacker, "bob@example.com"))
			.isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("tampered");
	}

	@Test
	void cleanupDeletesOnlyExpiredSecrets() {
		secrets.create("old", "alice@example.com");
		clock.advance(Duration.ofDays(6));
		String fresh = secrets.create("fresh", "alice@example.com");
		clock.advance(Duration.ofDays(1));

		secrets.deleteExpired();

		assertThat(jdbc.sql("SELECT count(*) FROM secret").query(Integer.class).single()).isEqualTo(1);
		assertThat(secrets.take(fresh, "bob@example.com")).hasValue("fresh");
	}

	private static byte[] hash(String token) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
		}
		catch (Exception ex) {
			throw new IllegalStateException(ex);
		}
	}
}
