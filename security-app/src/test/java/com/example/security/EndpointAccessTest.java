package com.example.security;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** Tasks 2, 3, 6, 7 and 8: who can call which endpoint. Users log in with their real email and password. */
class EndpointAccessTest extends IntegrationTest {

	@Test
	void aboutIsOpenWithoutLogin() throws Exception {
		mvc.perform(get("/about"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.application").value("security-app"));
	}

	@Test
	void infoReturnsStatsForUserWithViewInfo() throws Exception {
		mvc.perform(get("/info").with(httpBasic(INFO_USER, INFO_PASSWORD)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.application").value("MVC application"))
			.andExpect(jsonPath("$.user").value(INFO_USER))
			.andExpect(jsonPath("$.uptimeSeconds").isNumber())
			.andExpect(jsonPath("$.javaVersion").isString())
			.andExpect(jsonPath("$.randomNumber").isNumber());
	}

	@ParameterizedTest(name = "{0} {1} -> {2}")
	@CsvSource({
			"info@example.com,  info-pass-123,  /info,  200",
			"info@example.com,  info-pass-123,  /admin, 403",
			"admin@example.com, admin-pass-123, /info,  403",
			"admin@example.com, admin-pass-123, /admin, 200",
			"both@example.com,  both-pass-123,  /info,  200",
			"both@example.com,  both-pass-123,  /admin, 200",
	})
	void permissionsDecideAccess(String email, String password, String path, int expectedStatus) throws Exception {
		mvc.perform(get(path).with(httpBasic(email, password)))
			.andExpect(status().is(expectedStatus));
	}

	@Test
	void apiClientWithoutLoginGets401() throws Exception {
		mvc.perform(get("/info").accept(MediaType.APPLICATION_JSON))
			.andExpect(status().isUnauthorized())
			.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Basic realm=\"security-app\"")));
	}

	@Test
	void browserWithoutLoginIsSentToLoginPage() throws Exception {
		mvc.perform(get("/admin").accept(MediaType.TEXT_HTML))
			.andExpect(status().isFound())
			.andExpect(redirectedUrl("/login"));
	}

	@Test
	void everyOtherPathNeedsLogin() throws Exception {
		mvc.perform(get("/no-such-page").accept(MediaType.APPLICATION_JSON))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void emailIsCaseInsensitive() throws Exception {
		mvc.perform(get("/info").with(httpBasic("Info@Example.COM", INFO_PASSWORD)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.user").value(INFO_USER));
	}

	@Test
	void wrongPasswordGets401() throws Exception {
		mvc.perform(get("/info").with(httpBasic(INFO_USER, "wrong")))
			.andExpect(status().isUnauthorized());
	}
}
