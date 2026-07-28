package com.coding.exercise.bankapp.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.coding.exercise.bankapp.domain.AccountInformation;
import com.coding.exercise.bankapp.domain.AddressDetails;
import com.coding.exercise.bankapp.domain.BankInformation;
import com.coding.exercise.bankapp.domain.TransferDetails;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class AccountControllerIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	private RequestPostProcessor auth() {
		return httpBasic("bankapp", "changeit");
	}

	private static AccountInformation account(Long accountNumber, Double balance) {
		return AccountInformation.builder()
				.accountNumber(accountNumber)
				.accountStatus("ACTIVE")
				.accountType("CHECKING")
				.accountBalance(balance)
				.bankInformation(BankInformation.builder()
						.branchName("Downtown")
						.branchCode(101)
						.routingNumber(123456)
						.branchAddress(AddressDetails.builder()
								.address1("2 Bank St")
								.address2("Suite 5")
								.city("Springfield")
								.state("IL")
								.zip("62701")
								.country("USA")
								.build())
						.build())
				.build();
	}

	private void createCustomer(Long customerNumber, String firstName) throws Exception {
		mockMvc.perform(post("/customers/add")
				.with(auth())
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(
						CustomerControllerIntegrationTest.customer(customerNumber, firstName))))
				.andExpect(status().isCreated());
	}

	private void createAccount(Long customerNumber, AccountInformation accountInformation) throws Exception {
		mockMvc.perform(post("/accounts/add/{customerNumber}", customerNumber)
				.with(auth())
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(accountInformation)))
				.andExpect(status().isCreated())
				.andExpect(content().string("New Account created successfully."));
	}

	@Test
	@Disabled(CustomerControllerIntegrationTest.UUID_LOOKUP_DEFECT)
	void addAccountAndGetByAccountNumber() throws Exception {
		createCustomer(2001L, "Erin");
		createAccount(2001L, account(20011L, 500.0));

		mockMvc.perform(get("/accounts/{accountNumber}", 20011L).with(auth()))
				.andExpect(status().isFound())
				.andExpect(jsonPath("$.accountNumber").value(20011))
				.andExpect(jsonPath("$.accountBalance").value(500.0))
				.andExpect(jsonPath("$.accountType").value("CHECKING"))
				.andExpect(jsonPath("$.bankInformation.branchName").value("Downtown"));
	}

	@Test
	void getAccountReturnsNotFoundForUnknownAccount() throws Exception {
		mockMvc.perform(get("/accounts/{accountNumber}", 999011L).with(auth()))
				.andExpect(status().isNotFound())
				.andExpect(content().string("Account Number 999011 not found."));
	}

	@Test
	@Disabled(CustomerControllerIntegrationTest.UUID_LOOKUP_DEFECT)
	void transferFundsBetweenAccounts() throws Exception {
		createCustomer(2002L, "Frank");
		createAccount(2002L, account(20021L, 800.0));
		createAccount(2002L, account(20022L, 100.0));

		mockMvc.perform(put("/accounts/transfer/{customerNumber}", 2002L)
				.with(auth())
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(new TransferDetails(20021L, 20022L, 300.0))))
				.andExpect(status().isOk())
				.andExpect(content().string("Success: Amount transferred for Customer Number 2002"));

		mockMvc.perform(get("/accounts/{accountNumber}", 20021L).with(auth()))
				.andExpect(status().isFound())
				.andExpect(jsonPath("$.accountBalance").value(500.0));
		mockMvc.perform(get("/accounts/{accountNumber}", 20022L).with(auth()))
				.andExpect(status().isFound())
				.andExpect(jsonPath("$.accountBalance").value(400.0));
	}

	@Test
	@Disabled(CustomerControllerIntegrationTest.UUID_LOOKUP_DEFECT)
	void transferFailsWithInsufficientFunds() throws Exception {
		createCustomer(2003L, "Grace");
		createAccount(2003L, account(20031L, 50.0));
		createAccount(2003L, account(20032L, 10.0));

		mockMvc.perform(put("/accounts/transfer/{customerNumber}", 2003L)
				.with(auth())
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(new TransferDetails(20031L, 20032L, 500.0))))
				.andExpect(status().isBadRequest())
				.andExpect(content().string("Insufficient Funds."));
	}

	@Test
	void transferFailsForUnknownCustomer() throws Exception {
		mockMvc.perform(put("/accounts/transfer/{customerNumber}", 999004L)
				.with(auth())
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(new TransferDetails(20031L, 20032L, 5.0))))
				.andExpect(status().isNotFound())
				.andExpect(content().string("Customer Number 999004 not found."));
	}

	@Test
	@Disabled(CustomerControllerIntegrationTest.UUID_LOOKUP_DEFECT)
	void getTransactionsByAccountNumber() throws Exception {
		createCustomer(2004L, "Henry");
		createAccount(2004L, account(20041L, 900.0));
		createAccount(2004L, account(20042L, 0.0));

		mockMvc.perform(put("/accounts/transfer/{customerNumber}", 2004L)
				.with(auth())
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(new TransferDetails(20041L, 20042L, 150.0))))
				.andExpect(status().isOk());

		mockMvc.perform(get("/accounts/transactions/{accountNumber}", 20041L).with(auth()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].txType").value("DEBIT"))
				.andExpect(jsonPath("$[0].txAmount").value(150.0))
				.andExpect(jsonPath("$[0].accountNumber").value(20041));

		mockMvc.perform(get("/accounts/transactions/{accountNumber}", 20042L).with(auth()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].txType").value("CREDIT"));
	}

	@Test
	void getTransactionsReturnsEmptyListForUnknownAccount() throws Exception {
		mockMvc.perform(get("/accounts/transactions/{accountNumber}", 999012L).with(auth()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}
}
