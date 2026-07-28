package com.coding.exercise.bankapp.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:accountit;DB_CLOSE_DELAY=-1")
public class AccountControllerIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	private String customerJson(long customerNumber) {
		return "{"
				+ "\"firstName\":\"John\",\"lastName\":\"Doe\",\"middleName\":\"H\","
				+ "\"customerNumber\":" + customerNumber + ",\"status\":\"Active\","
				+ "\"customerAddress\":{\"address1\":\"123 Domain St\",\"address2\":\"Suite D\","
				+ "\"city\":\"Hermitage\",\"state\":\"TN\",\"zip\":\"37076\",\"country\":\"USA\"},"
				+ "\"contactDetails\":{\"emailId\":\"john@test.com\",\"homePhone\":\"6150000000\","
				+ "\"workPhone\":\"6151112222\"}"
				+ "}";
	}

	private String accountJson(long accountNumber, double balance, String accountType) {
		return "{"
				+ "\"accountNumber\":" + accountNumber + ","
				+ "\"accountBalance\":" + balance + ","
				+ "\"accountStatus\":\"Active\","
				+ "\"accountType\":\"" + accountType + "\","
				+ "\"accountCreated\":\"2019-05-05T22:01:05.964Z\","
				+ "\"bankInformation\":{\"branchName\":\"Nashville Shores\",\"branchCode\":65564,"
				+ "\"routingNumber\":234789876,"
				+ "\"branchAddress\":{\"address1\":\"123 Domain St\",\"address2\":\"Suite D\","
				+ "\"city\":\"Hermitage\",\"state\":\"TN\",\"zip\":\"37076\",\"country\":\"USA\"}}"
				+ "}";
	}

	private void addCustomer(long customerNumber) throws Exception {
		mockMvc.perform(post("/customers/add")
				.contentType(MediaType.APPLICATION_JSON)
				.content(customerJson(customerNumber)))
				.andExpect(status().isCreated());
	}

	private void addAccount(long customerNumber, long accountNumber, double balance) throws Exception {
		mockMvc.perform(post("/accounts/add/{customerNumber}", customerNumber)
				.contentType(MediaType.APPLICATION_JSON)
				.content(accountJson(accountNumber, balance, "Checking")))
				.andExpect(status().isCreated())
				.andExpect(content().string("New Account created successfully."));
	}

	@Test
	public void addNewAccountReturnsCreated() throws Exception {
		addCustomer(2000L);
		addAccount(2000L, 5000L, 8740.0);
	}

	@Test
	public void getByAccountNumberReturnsAccountDetails() throws Exception {
		addCustomer(2001L);
		addAccount(2001L, 5010L, 8740.0);

		mockMvc.perform(get("/accounts/{accountNumber}", 5010L))
				.andExpect(status().isFound())
				.andExpect(jsonPath("$.accountNumber").value(5010))
				.andExpect(jsonPath("$.accountBalance").value(8740.0))
				.andExpect(jsonPath("$.accountType").value("Checking"))
				.andExpect(jsonPath("$.bankInformation.branchName").value("Nashville Shores"))
				.andExpect(jsonPath("$.bankInformation.branchAddress.city").value("Hermitage"));
	}

	@Test
	public void getByUnknownAccountNumberReturnsNotFound() throws Exception {
		mockMvc.perform(get("/accounts/{accountNumber}", 888888L))
				.andExpect(status().isNotFound())
				.andExpect(content().string("Account Number 888888 not found."));
	}

	@Test
	public void transferBetweenAccountsUpdatesBalances() throws Exception {
		addCustomer(2002L);
		addAccount(2002L, 5020L, 1000.0);
		addAccount(2002L, 5021L, 500.0);

		mockMvc.perform(put("/accounts/transfer/{customerNumber}", 2002L)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"fromAccountNumber\":5020,\"toAccountNumber\":5021,\"transferAmount\":250.0}"))
				.andExpect(status().isOk())
				.andExpect(content().string("Success: Amount transferred for Customer Number 2002"));

		mockMvc.perform(get("/accounts/{accountNumber}", 5020L))
				.andExpect(jsonPath("$.accountBalance").value(750.0));
		mockMvc.perform(get("/accounts/{accountNumber}", 5021L))
				.andExpect(jsonPath("$.accountBalance").value(750.0));
	}

	@Test
	public void transferWithInsufficientFundsReturnsBadRequest() throws Exception {
		addCustomer(2003L);
		addAccount(2003L, 5030L, 100.0);
		addAccount(2003L, 5031L, 100.0);

		mockMvc.perform(put("/accounts/transfer/{customerNumber}", 2003L)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"fromAccountNumber\":5030,\"toAccountNumber\":5031,\"transferAmount\":5000.0}"))
				.andExpect(status().isBadRequest())
				.andExpect(content().string("Insufficient Funds."));
	}

	@Test
	public void transferForUnknownCustomerReturnsNotFound() throws Exception {
		mockMvc.perform(put("/accounts/transfer/{customerNumber}", 777777L)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"fromAccountNumber\":5030,\"toAccountNumber\":5031,\"transferAmount\":1.0}"))
				.andExpect(status().isNotFound())
				.andExpect(content().string("Customer Number 777777 not found."));
	}

	@Test
	public void transferFromUnknownAccountReturnsNotFound() throws Exception {
		addCustomer(2004L);
		addAccount(2004L, 5040L, 100.0);

		mockMvc.perform(put("/accounts/transfer/{customerNumber}", 2004L)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"fromAccountNumber\":666666,\"toAccountNumber\":5040,\"transferAmount\":1.0}"))
				.andExpect(status().isNotFound())
				.andExpect(content().string("From Account Number 666666 not found."));

		mockMvc.perform(put("/accounts/transfer/{customerNumber}", 2004L)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"fromAccountNumber\":5040,\"toAccountNumber\":666667,\"transferAmount\":1.0}"))
				.andExpect(status().isNotFound())
				.andExpect(content().string("To Account Number 666667 not found."));
	}

	@Test
	public void getTransactionsByAccountNumberReturnsTransferHistory() throws Exception {
		addCustomer(2005L);
		addAccount(2005L, 5050L, 1000.0);
		addAccount(2005L, 5051L, 0.0);

		mockMvc.perform(put("/accounts/transfer/{customerNumber}", 2005L)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"fromAccountNumber\":5050,\"toAccountNumber\":5051,\"transferAmount\":300.0}"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/accounts/transactions/{accountNumber}", 5050L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].txType").value("DEBIT"))
				.andExpect(jsonPath("$[0].txAmount").value(300.0))
				.andExpect(jsonPath("$[0].accountNumber").value(5050));

		mockMvc.perform(get("/accounts/transactions/{accountNumber}", 5051L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].txType").value("CREDIT"));
	}

	@Test
	public void getTransactionsForUnknownAccountReturnsEmptyList() throws Exception {
		mockMvc.perform(get("/accounts/transactions/{accountNumber}", 555555L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}
}
