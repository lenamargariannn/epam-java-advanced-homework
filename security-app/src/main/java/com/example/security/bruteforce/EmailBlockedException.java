package com.example.security.bruteforce;

import java.time.Instant;
import org.springframework.security.authentication.LockedException;

/** Thrown for a login with an email that is blocked, even when the password is right. */
public class EmailBlockedException extends LockedException {

	private final Instant blockedUntil;

	public EmailBlockedException(Instant blockedUntil) {
		super("Too many failed logins. This email is blocked until " + blockedUntil);
		this.blockedUntil = blockedUntil;
	}

	public Instant getBlockedUntil() {
		return blockedUntil;
	}
}
