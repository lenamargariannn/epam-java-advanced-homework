package com.example.secrets.config;

import com.example.secrets.user.Permission;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

	@Bean
	PasswordEncoder passwordEncoder() {
		return new DelegatingPasswordEncoder("bcrypt", Map.of("bcrypt", new BCryptPasswordEncoder(12)));
	}

	/**
	 * Every page, including the secret links, needs a login with the STANDARD permission (task 13). Spring Security
	 * generates the login page. The header settings keep the token out of the Referer header of any request the page
	 * makes, and Spring Security's default Cache-Control: no-store keeps a revealed secret out of the browser cache.
	 */
	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) {
		http
			.authorizeHttpRequests(auth -> auth
				.requestMatchers("/css/**", "/error").permitAll()
				.anyRequest().hasAuthority(Permission.STANDARD.getAuthority()))
			.formLogin(form -> form.usernameParameter("email"))
			.logout(logout -> logout.logoutSuccessUrl("/login?logout"))
			.headers(headers -> headers.referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER)));
		return http.build();
	}
}
