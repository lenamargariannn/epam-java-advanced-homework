package com.example.secrets.secret;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * AES-256-GCM. Each secret gets a fresh random 12-byte nonce. The token hash is bound in as additional authenticated
 * data, so a ciphertext copied into another row fails to decrypt instead of showing up under the wrong link.
 */
@Component
public class SecretCipher {

	private static final String TRANSFORMATION = "AES/GCM/NoPadding";
	private static final int NONCE_BYTES = 12;
	private static final int TAG_BITS = 128;

	private final SecretKey key;
	private final SecureRandom random = new SecureRandom();

	public SecretCipher(SecretProperties properties) {
		this.key = new SecretKeySpec(properties.keyBytes(), "AES");
	}

	public Encrypted encrypt(String plaintext, byte[] tokenHash) {
		byte[] nonce = new byte[NONCE_BYTES];
		random.nextBytes(nonce);
		try {
			Cipher cipher = Cipher.getInstance(TRANSFORMATION);
			cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
			cipher.updateAAD(tokenHash);
			return new Encrypted(nonce, cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8)));
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException("AES-GCM encryption failed", ex);
		}
	}

	/** Throws if the ciphertext, nonce or token hash was changed, or the key is different. */
	public String decrypt(Encrypted encrypted, byte[] tokenHash) {
		try {
			Cipher cipher = Cipher.getInstance(TRANSFORMATION);
			cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, encrypted.nonce()));
			cipher.updateAAD(tokenHash);
			return new String(cipher.doFinal(encrypted.ciphertext()), StandardCharsets.UTF_8);
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException("Secret could not be decrypted: wrong key or tampered data", ex);
		}
	}

	public record Encrypted(byte[] nonce, byte[] ciphertext) {
	}
}
