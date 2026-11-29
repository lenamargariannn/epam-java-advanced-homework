package com.example.security.user;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Loads users from PostgreSQL. The username Spring Security sees is the normalized email. */
@Service
public class DatabaseUserDetailsService implements UserDetailsService {

	private final AppUserRepository users;

	public DatabaseUserDetailsService(AppUserRepository users) {
		this.users = users;
	}

	@Override
	@Transactional(readOnly = true)
	public UserDetails loadUserByUsername(String email) {
		AppUser user = users.findByEmail(Emails.normalize(email))
				.orElseThrow(() -> new UsernameNotFoundException("No user with this email"));
		return User.withUsername(user.getEmail())
				.password(user.getPasswordHash())
				.authorities(user.getPermissions())
				.disabled(!user.isEnabled())
				.build();
	}
}
