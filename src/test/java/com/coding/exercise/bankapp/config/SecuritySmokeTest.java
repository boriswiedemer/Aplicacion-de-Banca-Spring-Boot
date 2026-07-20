package com.coding.exercise.bankapp.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Security regression smoke tests. Confirms that the public paths configured in
 * {@link SecurityConfig} ("/" and "/h2-console/**") remain permitted without
 * authentication, guarding the later Spring Security 6 rewrite.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecuritySmokeTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void rootPathIsPermittedWithoutAuthentication() throws Exception {
		int status = mockMvc.perform(get("/")).andReturn().getResponse().getStatus();
		assertThat(status)
				.as("'/' must be permitted (not challenged for authentication)")
				.isNotEqualTo(HttpStatus.UNAUTHORIZED.value())
				.isNotEqualTo(HttpStatus.FORBIDDEN.value());
	}

	@Test
	void h2ConsoleIsPermittedWithoutAuthentication() throws Exception {
		int status = mockMvc.perform(get("/h2-console/")).andReturn().getResponse().getStatus();
		assertThat(status)
				.as("'/h2-console/**' must be permitted (not challenged for authentication)")
				.isNotEqualTo(HttpStatus.UNAUTHORIZED.value())
				.isNotEqualTo(HttpStatus.FORBIDDEN.value());
	}
}
