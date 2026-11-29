package com.example.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.security.bruteforce.LoginAttemptService;
import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

/** Tasks 10 and 11: an email is blocked for 5 minutes after 3 failed logins, and blocked emails can be listed. */
class BruteForceTest extends IntegrationTest {

	@Autowired
	LoginAttemptService loginAttempts;

	private ResultActions login(String email, String password) throws Exception {
		return mvc.perform(formLogin("/login").userParameter("email").user(email).password(password));
	}

	private void failThreeTimes(String email) throws Exception {
		for (int i = 0; i < 3; i++) {
			login(email, "wrong-" + i).andExpect(redirectedUrl("/login?error"));
		}
	}

	@Test
	void twoFailuresDoNotBlock() throws Exception {
		login(INFO_USER, "wrong").andExpect(redirectedUrl("/login?error"));
		login(INFO_USER, "wrong").andExpect(redirectedUrl("/login?error"));

		login(INFO_USER, INFO_PASSWORD).andExpect(redirectedUrl("/"));
	}

	@Test
	void threeFailuresBlockTheRightPasswordForFiveMinutes() throws Exception {
		failThreeTimes(INFO_USER);

		login(INFO_USER, INFO_PASSWORD).andExpect(redirectedUrl("/login?error"));
		mvc.perform(get("/info").with(httpBasic(INFO_USER, INFO_PASSWORD))).andExpect(status().isUnauthorized());

		clock.advance(Duration.ofMinutes(4).plusSeconds(59));
		login(INFO_USER, INFO_PASSWORD).andExpect(redirectedUrl("/login?error"));

		clock.advance(Duration.ofSeconds(1));
		login(INFO_USER, INFO_PASSWORD).andExpect(redirectedUrl("/"));
	}

	@Test
	void loginPageSaysWhenTheEmailIsUnblocked() throws Exception {
		failThreeTimes(INFO_USER);
		MockHttpSession session = (MockHttpSession) login(INFO_USER, INFO_PASSWORD)
			.andReturn().getRequest().getSession();

		mvc.perform(get("/login?error").session(session))
			.andExpect(content().string(containsString("This email is blocked until")))
			.andExpect(content().string(containsString("10:05:00 UTC")));
	}

	@Test
	void failuresWhileBlockedDoNotExtendTheBlock() throws Exception {
		failThreeTimes(INFO_USER);
		clock.advance(Duration.ofMinutes(4));
		login(INFO_USER, "wrong-again").andExpect(redirectedUrl("/login?error"));

		clock.advance(Duration.ofMinutes(1));
		login(INFO_USER, INFO_PASSWORD).andExpect(redirectedUrl("/"));
	}

	@Test
	void failuresOlderThanFiveMinutesStopCounting() throws Exception {
		login(INFO_USER, "wrong").andExpect(redirectedUrl("/login?error"));
		login(INFO_USER, "wrong").andExpect(redirectedUrl("/login?error"));
		clock.advance(Duration.ofMinutes(6));
		login(INFO_USER, "wrong").andExpect(redirectedUrl("/login?error"));

		login(INFO_USER, INFO_PASSWORD).andExpect(redirectedUrl("/"));
	}

	@Test
	void successfulLoginResetsTheCount() throws Exception {
		login(INFO_USER, "wrong").andExpect(redirectedUrl("/login?error"));
		login(INFO_USER, "wrong").andExpect(redirectedUrl("/login?error"));
		login(INFO_USER, INFO_PASSWORD).andExpect(redirectedUrl("/"));
		login(INFO_USER, "wrong").andExpect(redirectedUrl("/login?error"));
		login(INFO_USER, "wrong").andExpect(redirectedUrl("/login?error"));

		login(INFO_USER, INFO_PASSWORD).andExpect(redirectedUrl("/"));
	}

	@Test
	void unknownEmailsAreBlockedTheSameWay() throws Exception {
		failThreeTimes("nobody@example.com");

		assertThat(loginAttempts.blockedUntil("nobody@example.com")).isPresent();
	}

	@Test
	void httpBasicFailuresCountToo() throws Exception {
		for (int i = 0; i < 3; i++) {
			mvc.perform(get("/info").with(httpBasic(INFO_USER, "wrong"))).andExpect(status().isUnauthorized());
		}

		login(INFO_USER, INFO_PASSWORD).andExpect(redirectedUrl("/login?error"));
	}

	@Test
	void blockedUsersEndpointListsBlockedEmails() throws Exception {
		failThreeTimes(INFO_USER);
		failThreeTimes("Nobody@Example.com");
		login(BOTH_USER, "wrong").andExpect(redirectedUrl("/login?error"));

		mvc.perform(get("/admin/blocked-users").with(httpBasic(ADMIN_USER, ADMIN_PASSWORD)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$", hasSize(2)))
			.andExpect(jsonPath("$[*].email").value(org.hamcrest.Matchers.containsInAnyOrder(
					INFO_USER, "nobody@example.com")))
			.andExpect(jsonPath("$[0].failedAttempts").value(3))
			.andExpect(jsonPath("$[0].blockedUntil").value("2026-12-01T10:05:00Z"));

		clock.advance(Duration.ofMinutes(5));
		mvc.perform(get("/admin/blocked-users").with(httpBasic(ADMIN_USER, ADMIN_PASSWORD)))
			.andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void blockedUsersEndpointNeedsViewAdmin() throws Exception {
		mvc.perform(get("/admin/blocked-users").with(httpBasic(INFO_USER, INFO_PASSWORD)))
			.andExpect(status().isForbidden());
	}

	@Test
	void concurrentFailuresAreAllCounted() throws Exception {
		int threads = 12;
		try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
			var tasks = IntStream.range(0, threads)
				.mapToObj(i -> (Callable<Object>) () -> loginAttempts.recordFailure("race@example.com"))
				.toList();
			for (var future : pool.invokeAll(tasks)) {
				future.get();
			}
		}

		Integer count = jdbc.sql("SELECT failed_count FROM login_attempt WHERE email = 'race@example.com'")
			.query(Integer.class).single();
		assertThat(count).isEqualTo(threads);
		assertThat(loginAttempts.blockedUntil("race@example.com")).hasValue(START.plus(Duration.ofMinutes(5)));
	}

	@Test
	void cleanupDeletesOnlyRowsThatNoLongerMatter() throws Exception {
		failThreeTimes(INFO_USER);
		login(BOTH_USER, "wrong").andExpect(redirectedUrl("/login?error"));
		clock.advance(Duration.ofMinutes(5));
		login(ADMIN_USER, "wrong").andExpect(redirectedUrl("/login?error"));

		loginAttempts.deleteExpired();

		var remaining = jdbc.sql("SELECT email FROM login_attempt").query(String.class).list();
		assertThat(remaining).containsExactly(ADMIN_USER);
	}
}
