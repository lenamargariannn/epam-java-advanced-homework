package com.example.crud;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Base64;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Full application context with the H2 test database, Flyway migrations, demo users and real JWTs. Requests go
 * through the token endpoint first, as a client would.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureMetrics // metrics export (Prometheus) is off in tests unless requested
@ActiveProfiles("test")
class CrudAppIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void adminRunsFullCrudCycleAndUserCanOnlyRead() throws Exception {
		String admin = bearer("admin", "admin-password");
		String user = bearer("user", "user-password");

		String created = mockMvc
			.perform(post("/api/products").header(HttpHeaders.AUTHORIZATION, admin)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name": "Desk lamp", "description": "LED", "price": 39.99, "stock": 4}
						"""))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		Integer id = JsonPath.read(created, "$.id");

		mockMvc.perform(get("/api/products/{id}", id).header(HttpHeaders.AUTHORIZATION, user))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value("Desk lamp"))
			.andExpect(jsonPath("$.price").value(39.99));

		mockMvc
			.perform(put("/api/products/{id}", id).header(HttpHeaders.AUTHORIZATION, user)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name": "Hacked", "price": 0, "stock": 0}
						"""))
			.andExpect(status().isForbidden());

		mockMvc
			.perform(put("/api/products/{id}", id).header(HttpHeaders.AUTHORIZATION, admin)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name": "Desk lamp", "description": "LED, dimmable", "price": 44.50, "stock": 0}
						"""))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.description").value("LED, dimmable"))
			.andExpect(jsonPath("$.stock").value(0));

		mockMvc.perform(get("/api/products").param("name", "lamp").header(HttpHeaders.AUTHORIZATION, user))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[?(@.id == %d)].price".formatted(id)).value(44.5));

		mockMvc.perform(delete("/api/products/{id}", id).header(HttpHeaders.AUTHORIZATION, admin))
			.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/products/{id}", id).header(HttpHeaders.AUTHORIZATION, admin))
			.andExpect(status().isNotFound());
	}

	@Test
	void tokenEndpointRejectsWrongPassword() throws Exception {
		mockMvc.perform(post("/auth/token").with(httpBasic("admin", "wrong"))).andExpect(status().isUnauthorized());
	}

	@Test
	void tokenCarriesRolesClaim() throws Exception {
		String body = mockMvc.perform(post("/auth/token").with(httpBasic("admin", "admin-password")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.token_type").value("Bearer"))
			.andExpect(jsonPath("$.expires_in").value(3600))
			.andReturn()
			.getResponse()
			.getContentAsString();
		String token = JsonPath.read(body, "$.access_token");

		String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
		assertThat(payload).contains("\"roles\":[\"").contains("ADMIN").contains("\"iss\":\"crud-app\"");
	}

	@Test
	void forgedTokenIsRejected() throws Exception {
		String token = bearer("admin", "admin-password");
		String tampered = token.substring(0, token.length() - 4) + "AAAA";

		mockMvc.perform(get("/api/products").header(HttpHeaders.AUTHORIZATION, tampered))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void healthShowsCustomIndicatorsToAdminOnly() throws Exception {
		mockMvc.perform(get("/actuator/health"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("UP"))
			.andExpect(jsonPath("$.components").doesNotExist());

		mockMvc.perform(get("/actuator/health").header(HttpHeaders.AUTHORIZATION, bearer("admin", "admin-password")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.components.productCatalog.status").value("UP"))
			.andExpect(jsonPath("$.components.productCatalog.details.products").isNumber())
			.andExpect(jsonPath("$.components.jwtSigning.status").value("UP"));
	}

	@Test
	void prometheusExposesCustomMetrics() throws Exception {
		bearer("user", "user-password");

		mockMvc.perform(get("/actuator/prometheus"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("products_catalog_size")))
			.andExpect(content().string(containsString("products_operations_total")))
			.andExpect(content().string(containsString("auth_tokens_issued_total")));
	}

	@Test
	void metricsEndpointRequiresAdmin() throws Exception {
		mockMvc.perform(get("/actuator/metrics").header(HttpHeaders.AUTHORIZATION, bearer("user", "user-password")))
			.andExpect(status().isForbidden());
	}

	private String bearer(String username, String password) throws Exception {
		String body = mockMvc.perform(post("/auth/token").with(httpBasic(username, password)))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return "Bearer " + JsonPath.read(body, "$.access_token");
	}

}
