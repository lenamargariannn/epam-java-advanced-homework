package com.example.secrets;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.secrets.secret.SecretProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;

/** The application refuses to start without a usable AES-256 key. */
class SecretPropertiesTest {

	@Test
	void missingKeyIsRejectedWithInstructions() {
		assertThatThrownBy(() -> new SecretProperties("", Duration.ofDays(7), 100))
			.hasMessageContaining("SECRET_ENCRYPTION_KEY")
			.hasMessageContaining("openssl rand -base64 32");
	}

	@Test
	void keyOfWrongLengthIsRejected() {
		assertThatThrownBy(() -> new SecretProperties("AAAAAAAAAAAAAAAAAAAAAA==", Duration.ofDays(7), 100))
			.hasMessageContaining("must be 32 bytes");
	}

	@Test
	void keyThatIsNotBase64IsRejected() {
		assertThatThrownBy(() -> new SecretProperties("not base64!", Duration.ofDays(7), 100))
			.hasMessageContaining("not valid Base64");
	}
}
