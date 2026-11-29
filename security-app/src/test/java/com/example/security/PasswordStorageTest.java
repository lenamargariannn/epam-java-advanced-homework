package com.example.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.security.user.AppUser;
import com.example.security.user.AppUserRepository;
import com.example.security.user.Permission;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

/** Tasks 4 and 5: users live in PostgreSQL, and passwords are stored as salted BCrypt hashes. */
class PasswordStorageTest extends IntegrationTest {

	@Autowired
	AppUserRepository users;

	@Autowired
	PasswordEncoder passwordEncoder;

	@Test
	void demoUsersAreStoredWithTheirPermissions() {
		assertThat(users.findByEmail(INFO_USER)).get()
			.extracting(AppUser::getPermissions).isEqualTo(Set.of(Permission.VIEW_INFO));
		assertThat(users.findByEmail(ADMIN_USER)).get()
			.extracting(AppUser::getPermissions).isEqualTo(Set.of(Permission.VIEW_ADMIN));
		assertThat(users.findByEmail(BOTH_USER)).get()
			.extracting(AppUser::getPermissions).isEqualTo(Set.of(Permission.VIEW_INFO, Permission.VIEW_ADMIN));
	}

	@Test
	void storedHashIsBcryptWithCost12() {
		String stored = jdbc.sql("SELECT password_hash FROM app_user WHERE email = :email")
			.param("email", INFO_USER).query(String.class).single();

		assertThat(stored).startsWith("{bcrypt}$2a$12$").hasSize("{bcrypt}".length() + 60);
		assertThat(stored).doesNotContain(INFO_PASSWORD);
		assertThat(passwordEncoder.matches(INFO_PASSWORD, stored)).isTrue();
	}

	@Test
	@Transactional
	void samePasswordGetsADifferentSaltForEachUser() {
		AppUser first = users.save(new AppUser("salt-a@example.com", passwordEncoder.encode("same"), Set.of()));
		AppUser second = users.save(new AppUser("salt-b@example.com", passwordEncoder.encode("same"), Set.of()));

		// BCrypt layout after the prefix: $2a$12$ then a 22-character salt, then the 31-character hash.
		String firstSalt = first.getPasswordHash().substring("{bcrypt}$2a$12$".length(), "{bcrypt}$2a$12$".length() + 22);
		String secondSalt = second.getPasswordHash().substring("{bcrypt}$2a$12$".length(), "{bcrypt}$2a$12$".length() + 22);

		assertThat(first.getPasswordHash()).isNotEqualTo(second.getPasswordHash());
		assertThat(firstSalt).isNotEqualTo(secondSalt);
		assertThat(passwordEncoder.matches("same", first.getPasswordHash())).isTrue();
		assertThat(passwordEncoder.matches("same", second.getPasswordHash())).isTrue();
	}
}
