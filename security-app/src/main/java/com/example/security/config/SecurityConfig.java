package com.example.security.config;

import com.example.security.bruteforce.BruteForceAuthenticationProvider;
import com.example.security.bruteforce.LoginAttemptService;
import com.example.security.user.Permission;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.authentication.www.BasicAuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

	static final String REALM = "security-app";

	/**
	 * BCrypt with cost 12. Each call to {@code encode} makes a random 16-byte salt and stores it inside the hash, so
	 * there is no separate salt column. The {@code {bcrypt}} prefix lets the algorithm change later without a
	 * migration: old hashes keep matching under their prefix.
	 */
	@Bean
	PasswordEncoder passwordEncoder() {
		return new DelegatingPasswordEncoder("bcrypt", Map.of("bcrypt", new BCryptPasswordEncoder(12)));
	}

	@Bean
	AuthenticationManager authenticationManager(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder,
			LoginAttemptService loginAttempts) {
		DaoAuthenticationProvider passwordCheck = new DaoAuthenticationProvider(userDetailsService);
		passwordCheck.setPasswordEncoder(passwordEncoder);
		return new ProviderManager(new BruteForceAuthenticationProvider(passwordCheck, loginAttempts));
	}

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, AuthenticationManager authenticationManager) {
		MediaTypeRequestMatcher browser = new MediaTypeRequestMatcher(MediaType.TEXT_HTML);
		browser.setIgnoredMediaTypes(java.util.Set.of(MediaType.ALL));
		BasicAuthenticationEntryPoint basic = new BasicAuthenticationEntryPoint();
		basic.setRealmName(REALM);

		http
			.authenticationManager(authenticationManager)
			.authorizeHttpRequests(auth -> auth
				.requestMatchers("/about", "/login", "/css/**", "/error").permitAll()
				.requestMatchers("/info").hasAuthority(Permission.VIEW_INFO.getAuthority())
				.requestMatchers("/admin", "/admin/**").hasAuthority(Permission.VIEW_ADMIN.getAuthority())
				.anyRequest().authenticated())
			.formLogin(form -> form
				.loginPage("/login")
				.usernameParameter("email")
				.passwordParameter("password")
				.defaultSuccessUrl("/", false)
				.failureUrl("/login?error"))
			.logout(logout -> logout
				.logoutUrl("/logout")
				.logoutSuccessUrl("/login?logout"))
			.httpBasic(httpBasic -> httpBasic.realmName(REALM))
			// A browser without a session goes to the login page; curl and other API clients get 401.
			.exceptionHandling(errors -> errors
				.defaultAuthenticationEntryPointFor(new LoginUrlAuthenticationEntryPoint("/login"), browser)
				.defaultAuthenticationEntryPointFor(basic, AnyRequestMatcher.INSTANCE));
		return http.build();
	}
}
