package com.example.security.user;

import java.util.List;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** The users {@link DemoUsersSeeder} creates, from {@code application-demo.yml}. */
@ConfigurationProperties("app")
public record DemoUsersProperties(List<DemoUser> demoUsers) {

	public DemoUsersProperties {
		demoUsers = demoUsers == null ? List.of() : List.copyOf(demoUsers);
	}

	public record DemoUser(String email, String password, Set<Permission> permissions) {

		public DemoUser {
			permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
		}
	}
}
