package com.example.crud.product;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.example.crud.security.SecurityConfig;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Web layer only: the service is mocked, the real security rules from SecurityConfig apply. */
@WebMvcTest(ProductController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("test")
class ProductControllerTest {

	private static final String VALID_BODY = """
			{"name": "Mouse", "description": "Wireless", "price": 25.00, "stock": 7}
			""";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private ProductService service;

	@MockitoBean
	private UserDetailsService userDetailsService;

	@Test
	void listReturnsProductsForUser() throws Exception {
		given(service.findAll(null)).willReturn(List.of(response(1L, "Mouse")));

		mockMvc.perform(get("/api/products").with(asUser()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].id").value(1))
			.andExpect(jsonPath("$[0].name").value("Mouse"));
	}

	@Test
	void listPassesNameFilter() throws Exception {
		given(service.findAll("mo")).willReturn(List.of(response(1L, "Mouse")));

		mockMvc.perform(get("/api/products").param("name", "mo").with(asUser()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(1));
	}

	@Test
	void getUnknownProductReturns404Problem() throws Exception {
		given(service.findById(99L)).willThrow(new ProductNotFoundException(99L));

		mockMvc.perform(get("/api/products/99").with(asUser()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.detail").value("Product 99 not found"));
	}

	@Test
	void requestWithoutTokenIsRejected() throws Exception {
		mockMvc.perform(get("/api/products")).andExpect(status().isUnauthorized());
	}

	@Test
	void createByAdminReturns201WithLocation() throws Exception {
		given(service.create(any())).willReturn(response(5L, "Mouse"));

		mockMvc.perform(post("/api/products").with(asAdmin()).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
			.andExpect(status().isCreated())
			.andExpect(header().string("Location", "http://localhost/api/products/5"))
			.andExpect(jsonPath("$.id").value(5));
	}

	@Test
	void createByUserIsForbidden() throws Exception {
		mockMvc.perform(post("/api/products").with(asUser()).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
			.andExpect(status().isForbidden());
		verifyNoInteractions(service);
	}

	@Test
	void createWithInvalidBodyReturns400() throws Exception {
		mockMvc
			.perform(post("/api/products").with(asAdmin())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name": "", "price": -1, "stock": null}
						"""))
			.andExpect(status().isBadRequest());
		verifyNoInteractions(service);
	}

	@Test
	void updateByAdminDelegatesToService() throws Exception {
		given(service.update(eq(3L), any())).willReturn(response(3L, "Mouse"));

		mockMvc.perform(put("/api/products/3").with(asAdmin()).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(3));
	}

	@Test
	void deleteByAdminReturns204() throws Exception {
		mockMvc.perform(delete("/api/products/3").with(asAdmin())).andExpect(status().isNoContent());
		verify(service).delete(3L);
	}

	@Test
	void deleteOfUnknownProductReturns404() throws Exception {
		willThrow(new ProductNotFoundException(3L)).given(service).delete(3L);

		mockMvc.perform(delete("/api/products/3").with(asAdmin())).andExpect(status().isNotFound());
	}

	private static RequestPostProcessor asUser() {
		return jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"));
	}

	private static RequestPostProcessor asAdmin() {
		return jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_ADMIN"));
	}

	private static ProductResponse response(Long id, String name) {
		Instant now = Instant.parse("2026-01-01T00:00:00Z");
		return new ProductResponse(id, name, null, new BigDecimal("25.00"), 7, now, now);
	}

}
