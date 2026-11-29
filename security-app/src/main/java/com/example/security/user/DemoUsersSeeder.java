package com.example.security.user;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the demo users on startup if they do not exist yet. Runs only with the {@code demo} profile. */
@Component
@Profile("demo")
public class DemoUsersSeeder implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(DemoUsersSeeder.class);

	private final DemoUsersProperties properties;
	private final AppUserRepository users;
	private final PasswordEncoder passwordEncoder;

	public DemoUsersSeeder(DemoUsersProperties properties, AppUserRepository users, PasswordEncoder passwordEncoder) {
		this.properties = properties;
		this.users = users;
		this.passwordEncoder = passwordEncoder;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		for (DemoUsersProperties.DemoUser demo : properties.demoUsers()) {
			String email = Emails.normalize(demo.email());
			if (users.existsByEmail(email)) {
				continue;
			}
			users.save(new AppUser(email, passwordEncoder.encode(demo.password()), demo.permissions()));
			log.info("Created demo user {} with permissions {}", email, demo.permissions());
		}
	}
}
