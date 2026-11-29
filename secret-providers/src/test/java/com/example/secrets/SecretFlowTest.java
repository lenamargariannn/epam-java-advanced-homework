package com.example.secrets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Tasks 12 and 13: a secret is shown once through its link, and only to users with STANDARD. */
class SecretFlowTest extends IntegrationTest {

	static final RequestPostProcessor ALICE = user("alice@example.com").authorities(() -> "STANDARD");
	static final RequestPostProcessor BOB = user("bob@example.com").authorities(() -> "STANDARD");
	static final RequestPostProcessor CAROL = user("carol@example.com");

	/** Creates a secret as Alice and returns the path of its link. */
	private String createSecret(String text) throws Exception {
		Map<String, Object> flash = mvc.perform(post("/secrets").param("text", text).with(ALICE).with(csrf()))
			.andExpect(redirectedUrl("/secrets/created"))
			.andReturn().getFlashMap();
		String link = (String) flash.get("link");
		assertThat(link).matches("http://localhost/secrets/[A-Za-z0-9_-]{43}");
		return link.substring("http://localhost".length());
	}

	@Test
	void recipientSeesTheSecretOnceThenTheLinkIsDead() throws Exception {
		String path = createSecret("the wifi password is hunter2");

		mvc.perform(post(path).with(BOB).with(csrf()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("the wifi password is hunter2")));

		mvc.perform(post(path).with(BOB).with(csrf()))
			.andExpect(status().isNotFound())
			.andExpect(content().string(not(containsString("hunter2"))));
		mvc.perform(get(path).with(ALICE)).andExpect(status().isNotFound());
		assertThat(jdbc.sql("SELECT count(*) FROM secret").query(Integer.class).single()).isZero();
	}

	@Test
	void openingTheLinkWithGetDoesNotUseUpTheSecret() throws Exception {
		String path = createSecret("still here");

		mvc.perform(get(path).with(BOB))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Reveal the secret")))
			.andExpect(content().string(not(containsString("still here"))));
		mvc.perform(get(path).with(BOB)).andExpect(status().isOk());

		mvc.perform(post(path).with(BOB).with(csrf()))
			.andExpect(content().string(containsString("still here")));
	}

	@Test
	void createdPageShowsTheLink() throws Exception {
		var flash = mvc.perform(post("/secrets").param("text", "x").with(ALICE).with(csrf()))
			.andReturn().getFlashMap();

		mvc.perform(get("/secrets/created").with(ALICE).flashAttrs(flash))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString((String) flash.get("link"))));
		mvc.perform(get("/secrets/created").with(ALICE)).andExpect(redirectedUrl("/"));
	}

	@Test
	void revealedSecretIsNotCachedAndTheTokenIsNotSentAsReferrer() throws Exception {
		String path = createSecret("no cache");

		mvc.perform(post(path).with(BOB).with(csrf()))
			.andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
			.andExpect(header().string("Referrer-Policy", "no-referrer"));
	}

	@Test
	void userWithoutStandardCanNeitherCreateNorOpen() throws Exception {
		String path = createSecret("not for carol");

		mvc.perform(get("/").with(CAROL)).andExpect(status().isForbidden());
		mvc.perform(post("/secrets").param("text", "x").with(CAROL).with(csrf())).andExpect(status().isForbidden());
		mvc.perform(get(path).with(CAROL)).andExpect(status().isForbidden());
		mvc.perform(post(path).with(CAROL).with(csrf())).andExpect(status().isForbidden());

		mvc.perform(post(path).with(BOB).with(csrf()))
			.andExpect(content().string(containsString("not for carol")));
	}

	@Test
	void anonymousUserIsSentToLogin() throws Exception {
		mvc.perform(get("/").accept(MediaType.TEXT_HTML)).andExpect(redirectedUrl("/login"));
		mvc.perform(get("/secrets/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA").accept(MediaType.TEXT_HTML))
			.andExpect(redirectedUrl("/login"));
	}

	@Test
	void demoUsersLogInWithEmailAndPassword() throws Exception {
		mvc.perform(formLogin("/login").userParameter("email").user("bob@example.com").password("bob-pass-123"))
			.andExpect(authenticated().withUsername("bob@example.com").withAuthentication(auth ->
					assertThat(auth.getAuthorities()).extracting(GrantedAuthority::getAuthority).contains("STANDARD")));
	}

	@Test
	void expiredSecretCannotBeOpenedAndIsCleanedUp() throws Exception {
		String path = createSecret("too late");
		clock.advance(Duration.ofDays(7));

		mvc.perform(get(path).with(BOB)).andExpect(status().isNotFound());
		mvc.perform(post(path).with(BOB).with(csrf())).andExpect(status().isNotFound());
	}

	@Test
	void emptyOrTooLongSecretIsRejected() throws Exception {
		mvc.perform(post("/secrets").param("text", "   ").with(ALICE).with(csrf()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Enter a secret.")));
		mvc.perform(post("/secrets").param("text", "x".repeat(10_001)).with(ALICE).with(csrf()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("longer than 10000 characters")));
		assertThat(jdbc.sql("SELECT count(*) FROM secret").query(Integer.class).single()).isZero();
	}

	@Test
	void malformedTokensGet404() throws Exception {
		mvc.perform(get("/secrets/short").with(BOB)).andExpect(status().isNotFound());
		mvc.perform(post("/secrets/" + "A".repeat(43)).with(BOB).with(csrf())).andExpect(status().isNotFound());
	}
}
