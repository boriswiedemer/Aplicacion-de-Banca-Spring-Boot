package com.coding.exercise.bankapp.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;

import com.coding.exercise.bankapp.domain.CustomerDetails;
import com.coding.exercise.bankapp.service.BankingServiceImpl;

/**
 * Lightweight regression smoke tests for the REST controllers. Each endpoint is
 * exercised through the full application context (with security applied) while
 * the service layer is mocked, to confirm the request mappings stay wired.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ControllerSmokeTest {

	@org.springframework.beans.factory.annotation.Autowired
	private MockMvc mockMvc;

	@MockBean
	private BankingServiceImpl bankingService;

	@Test
	void getAllCustomersEndpointIsWired() throws Exception {
		given(bankingService.findAll()).willReturn(Collections.<CustomerDetails>emptyList());

		mockMvc.perform(get("/customers/all").with(user("bankapp")))
				.andExpect(status().isOk());
	}

	@Test
	void getCustomerEndpointIsWired() throws Exception {
		given(bankingService.findByCustomerNumber(anyLong())).willReturn(new CustomerDetails());

		mockMvc.perform(get("/customers/1001").with(user("bankapp")))
				.andExpect(status().isOk());
	}

	@Test
	void addCustomerEndpointIsWired() throws Exception {
		given(bankingService.addCustomer(any())).willReturn(ResponseEntity.ok("created"));

		mockMvc.perform(post("/customers/add").with(user("bankapp")).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isOk());
	}

	@Test
	void deleteCustomerEndpointIsWired() throws Exception {
		given(bankingService.deleteCustomer(anyLong())).willReturn(ResponseEntity.ok("deleted"));

		mockMvc.perform(delete("/customers/1001").with(user("bankapp")).with(csrf()))
				.andExpect(status().isOk());
	}

	@Test
	void getAccountEndpointIsWired() throws Exception {
		given(bankingService.findByAccountNumber(anyLong())).willReturn(ResponseEntity.ok("account"));

		mockMvc.perform(get("/accounts/5000").with(user("bankapp")))
				.andExpect(status().isOk());
	}

	@Test
	void getTransactionsEndpointIsWired() throws Exception {
		given(bankingService.findTransactionsByAccountNumber(anyLong()))
				.willReturn(Collections.emptyList());

		mockMvc.perform(get("/accounts/transactions/5000").with(user("bankapp")))
				.andExpect(status().isOk());
	}

	@Test
	void transferEndpointIsWired() throws Exception {
		given(bankingService.transferDetails(any(), anyLong())).willReturn(ResponseEntity.ok("ok"));

		mockMvc.perform(put("/accounts/transfer/1001").with(user("bankapp")).with(csrf())
				.contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isOk());
	}
}
