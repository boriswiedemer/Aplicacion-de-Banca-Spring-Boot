package com.coding.exercise.bankapp.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:customerit;DB_CLOSE_DELAY=-1")
public class CustomerControllerIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	private String customerJson(long customerNumber, String firstName) {
		return "{"
				+ "\"firstName\":\"" + firstName + "\","
				+ "\"lastName\":\"Doe\","
				+ "\"middleName\":\"H\","
				+ "\"customerNumber\":" + customerNumber + ","
				+ "\"status\":\"Active\","
				+ "\"customerAddress\":{\"address1\":\"123 Domain St\",\"address2\":\"Suite D\","
				+ "\"city\":\"Hermitage\",\"state\":\"TN\",\"zip\":\"37076\",\"country\":\"USA\"},"
				+ "\"contactDetails\":{\"emailId\":\"john@test.com\",\"homePhone\":\"6150000000\","
				+ "\"workPhone\":\"6151112222\"}"
				+ "}";
	}

	private void addCustomer(long customerNumber, String firstName) throws Exception {
		mockMvc.perform(post("/customers/add")
				.contentType(MediaType.APPLICATION_JSON)
				.content(customerJson(customerNumber, firstName)))
				.andExpect(status().isCreated())
				.andExpect(content().string("New Customer created successfully."));
	}

	@Test
	public void addCustomerReturnsCreated() throws Exception {
		addCustomer(1000L, "John");
	}

	@Test
	public void getAllCustomersReturnsRegisteredCustomer() throws Exception {
		addCustomer(1001L, "Jane");

		mockMvc.perform(get("/customers/all"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.customerNumber == 1001)].firstName").value("Jane"));
	}

	@Test
	public void getCustomerByNumberReturnsCustomerDetails() throws Exception {
		addCustomer(1002L, "Mary");

		mockMvc.perform(get("/customers/{customerNumber}", 1002L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.firstName").value("Mary"))
				.andExpect(jsonPath("$.lastName").value("Doe"))
				.andExpect(jsonPath("$.status").value("Active"))
				.andExpect(jsonPath("$.customerAddress.city").value("Hermitage"))
				.andExpect(jsonPath("$.contactDetails.emailId").value("john@test.com"));
	}

	@Test
	public void getCustomerByUnknownNumberReturnsEmptyBody() throws Exception {
		mockMvc.perform(get("/customers/{customerNumber}", 999999L))
				.andExpect(status().isOk())
				.andExpect(content().string(""));
	}

	@Test
	public void updateCustomerReturnsOk() throws Exception {
		addCustomer(1003L, "Paul");

		mockMvc.perform(put("/customers/{customerNumber}", 1003L)
				.contentType(MediaType.APPLICATION_JSON)
				.content(customerJson(1003L, "Paula")))
				.andExpect(status().isOk())
				.andExpect(content().string("Success: Customer updated."));

		mockMvc.perform(get("/customers/{customerNumber}", 1003L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.firstName").value("Paula"));
	}

	@Test
	public void updateUnknownCustomerReturnsNotFound() throws Exception {
		mockMvc.perform(put("/customers/{customerNumber}", 999998L)
				.contentType(MediaType.APPLICATION_JSON)
				.content(customerJson(999998L, "Ghost")))
				.andExpect(status().isNotFound())
				.andExpect(content().string("Customer Number 999998 not found."));
	}

	@Test
	public void deleteCustomerReturnsOk() throws Exception {
		addCustomer(1004L, "Peter");

		mockMvc.perform(delete("/customers/{customerNumber}", 1004L))
				.andExpect(status().isOk())
				.andExpect(content().string("Success: Customer deleted."));
	}

	@Test
	@WithAnonymousUser
	public void anonymousRequestIsPermitted() throws Exception {
		mockMvc.perform(get("/customers/all"))
				.andExpect(status().isOk());
	}

	@Test
	public void deleteUnknownCustomerReturnsBadRequest() throws Exception {
		mockMvc.perform(delete("/customers/{customerNumber}", 999997L))
				.andExpect(status().isBadRequest())
				.andExpect(content().string("Customer does not exist."));
	}
}
