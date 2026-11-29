package com.example.security;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

/** Task 9: the custom login and logout pages. */
class LoginPagesTest extends IntegrationTest {

	@Test
	void loginPageIsOpenAndPostsEmailAndPassword() throws Exception {
		mvc.perform(get("/login"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("name=\"email\"")))
			.andExpect(content().string(containsString("name=\"password\"")))
			.andExpect(content().string(containsString("name=\"_csrf\"")));
	}

	@Test
	void formLoginWithEmailAndPasswordSucceeds() throws Exception {
		mvc.perform(formLogin("/login").userParameter("email").user(BOTH_USER).password(BOTH_PASSWORD))
			.andExpect(redirectedUrl("/"))
			.andExpect(authenticated().withUsername(BOTH_USER));
	}

	@Test
	void homePageListsThePermissionsOfTheLoggedInUser() throws Exception {
		MockHttpSession session = (MockHttpSession) mvc.perform(
				formLogin("/login").userParameter("email").user(BOTH_USER).password(BOTH_PASSWORD))
			.andReturn().getRequest().getSession();

		mvc.perform(get("/").session(session))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("<code>VIEW_ADMIN</code>")))
			.andExpect(content().string(containsString("<code>VIEW_INFO</code>")))
			.andExpect(content().string(org.hamcrest.Matchers.not(containsString("FACTOR_PASSWORD"))));
	}

	@Test
	void wrongPasswordShowsErrorOnLoginPage() throws Exception {
		MockHttpSession session = (MockHttpSession) mvc.perform(formLogin("/login").userParameter("email").user(BOTH_USER).password("wrong"))
			.andExpect(redirectedUrl("/login?error"))
			.andExpect(unauthenticated())
			.andReturn().getRequest().getSession();

		mvc.perform(get("/login?error").session(session))
			.andExpect(content().string(containsString("Wrong email or password.")));
	}

	@Test
	void logoutPageAsksForConfirmationWithAPostForm() throws Exception {
		mvc.perform(get("/logout").with(user(INFO_USER)))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("method=\"post\"")))
			.andExpect(content().string(containsString(INFO_USER)));
	}

	@Test
	void logoutPostFromBrowserEndsSessionAndShowsMessage() throws Exception {
		mvc.perform(post("/logout").with(user(INFO_USER)).with(csrf()).accept(MediaType.TEXT_HTML))
			.andExpect(redirectedUrl("/login?logout"))
			.andExpect(unauthenticated());

		mvc.perform(get("/login?logout"))
			.andExpect(content().string(containsString("You have been logged out.")));
	}

	@Test
	void logoutPostFromApiClientReturns204() throws Exception {
		mvc.perform(post("/logout").with(user(INFO_USER)).with(csrf()).accept(MediaType.APPLICATION_JSON))
			.andExpect(status().isNoContent())
			.andExpect(unauthenticated());
	}

	@Test
	void logoutWithoutCsrfTokenIsRejected() throws Exception {
		mvc.perform(post("/logout").with(user(INFO_USER)))
			.andExpect(status().isForbidden());
	}
}
