package com.example.security.user;

import java.util.Locale;

/** Emails are compared and stored trimmed and lowercase, so {@code Info@Example.com} and {@code info@example.com} are one user. */
public final class Emails {

	public static final int MAX_LENGTH = 254;

	private Emails() {
	}

	public static String normalize(String email) {
		return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
	}
}
