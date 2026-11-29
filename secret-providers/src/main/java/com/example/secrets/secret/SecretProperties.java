package com.example.secrets.secret;

import java.time.Duration;
import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.secrets")
public record SecretProperties(String encryptionKey, Duration timeToLive, int maxLength) {

	public SecretProperties {
		if (encryptionKey == null || encryptionKey.isBlank()) {
			throw new IllegalArgumentException(
					"app.secrets.encryption-key is not set. Set SECRET_ENCRYPTION_KEY to 32 random bytes in Base64, "
							+ "for example the output of: openssl rand -base64 32");
		}
		byte[] key;
		try {
			key = Base64.getDecoder().decode(encryptionKey.strip());
		}
		catch (IllegalArgumentException ex) {
			throw new IllegalArgumentException("app.secrets.encryption-key is not valid Base64", ex);
		}
		if (key.length != 32) {
			throw new IllegalArgumentException(
					"app.secrets.encryption-key must be 32 bytes (AES-256), got " + key.length);
		}
		if (timeToLive == null || timeToLive.isNegative() || timeToLive.isZero()) {
			throw new IllegalArgumentException("app.secrets.time-to-live must be positive");
		}
		if (maxLength < 1) {
			throw new IllegalArgumentException("app.secrets.max-length must be at least 1");
		}
	}

	byte[] keyBytes() {
		return Base64.getDecoder().decode(encryptionKey.strip());
	}
}
