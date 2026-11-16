package com.example.crud.security;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Loads accounts from the {@code app_user} table for HTTP Basic login on the token endpoint. */
@Service
public class DatabaseUserDetailsService implements UserDetailsService {

	private final AppUserRepository repository;

	public DatabaseUserDetailsService(AppUserRepository repository) {
		this.repository = repository;
	}

	@Override
	public UserDetails loadUserByUsername(String username) {
		AppUser user = repository.findByUsername(username)
			.orElseThrow(() -> new UsernameNotFoundException("Unknown user " + username));
		return User.withUsername(user.getUsername())
			.password(user.getPassword())
			.disabled(!user.isEnabled())
			.roles(user.getRoles().stream().map(Role::name).toArray(String[]::new))
			.build();
	}

}
