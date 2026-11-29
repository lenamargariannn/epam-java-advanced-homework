package com.example.security.bruteforce;

import com.example.security.user.Emails;
import java.util.Optional;
import java.time.Instant;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

/**
 * Wraps the password check. A blocked email is rejected before its password is checked, so the right password does
 * not get through during a block. Form login and HTTP Basic both authenticate through this provider.
 */
public class BruteForceAuthenticationProvider implements AuthenticationProvider {

	private final AuthenticationProvider delegate;
	private final LoginAttemptService attempts;

	public BruteForceAuthenticationProvider(AuthenticationProvider delegate, LoginAttemptService attempts) {
		this.delegate = delegate;
		this.attempts = attempts;
	}

	@Override
	public Authentication authenticate(Authentication authentication) {
		String email = Emails.normalize(authentication.getName());
		if (email.isEmpty() || email.length() > Emails.MAX_LENGTH) {
			// No user can have this email, and it would not fit in login_attempt.email.
			throw new BadCredentialsException("Bad credentials");
		}

		Optional<Instant> blocked = attempts.blockedUntil(email);
		if (blocked.isPresent()) {
			throw new EmailBlockedException(blocked.get());
		}

		Authentication result;
		try {
			result = delegate.authenticate(authentication);
		}
		catch (BadCredentialsException ex) {
			// DaoAuthenticationProvider reports an unknown email as bad credentials too, so unknown emails are
			// counted and blocked the same way, and the response does not reveal whether a user exists.
			Optional<Instant> nowBlocked = attempts.recordFailure(email);
			if (nowBlocked.isPresent()) {
				throw new EmailBlockedException(nowBlocked.get());
			}
			throw ex;
		}
		attempts.reset(email);
		return result;
	}

	@Override
	public boolean supports(Class<?> authentication) {
		return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
	}
}
