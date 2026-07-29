package com.coding.exercise.bankapp.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.coding.exercise.bankapp.domain.CustomerDetails;
import com.coding.exercise.bankapp.service.BankingServiceImpl;
import com.coding.exercise.bankapp.testsupport.TestData;
import com.fasterxml.jackson.databind.ObjectMapper;

@WebMvcTest(CustomerController.class)
@AutoConfigureMockMvc(addFilters = false)
class CustomerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private BankingServiceImpl bankingService;

    @Test
    void getAllCustomersReturnsJsonArray() throws Exception {
        when(bankingService.findAll())
                .thenReturn(List.of(TestData.customerDetails(1000L), TestData.customerDetails(1001L)));

        mockMvc.perform(get("/customers/all"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].customerNumber").value(1000))
                .andExpect(jsonPath("$[0].firstName").value("John"))
                .andExpect(jsonPath("$[0].contactDetails.emailId").value("john@test.com"))
                .andExpect(jsonPath("$[1].customerNumber").value(1001));
    }

    @Test
    void getCustomerPassesPathVariableToService() throws Exception {
        when(bankingService.findByCustomerNumber(1000L)).thenReturn(TestData.customerDetails(1000L));

        mockMvc.perform(get("/customers/1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerNumber").value(1000))
                .andExpect(jsonPath("$.customerAddress.city").value("Dallas"));

        verify(bankingService).findByCustomerNumber(1000L);
    }

    @Test
    void addCustomerReturnsServiceStatusAndDeserialisesBody() throws Exception {
        when(bankingService.addCustomer(any(CustomerDetails.class)))
                .thenReturn(ResponseEntity.status(HttpStatus.CREATED).body("New Customer created successfully."));

        mockMvc.perform(post("/customers/add")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(TestData.customerDetails(1000L))))
                .andExpect(status().isCreated())
                .andExpect(content().string("New Customer created successfully."));

        ArgumentCaptor<CustomerDetails> captor = ArgumentCaptor.forClass(CustomerDetails.class);
        verify(bankingService).addCustomer(captor.capture());
        assertThat(captor.getValue().getCustomerNumber()).isEqualTo(1000L);
        assertThat(captor.getValue().getContactDetails().getEmailId()).isEqualTo("john@test.com");
    }

    @Test
    void updateCustomerPropagatesNotFound() throws Exception {
        when(bankingService.updateCustomer(any(CustomerDetails.class), eq(9999L)))
                .thenReturn(ResponseEntity.status(HttpStatus.NOT_FOUND).body("Customer Number 9999 not found."));

        mockMvc.perform(put("/customers/9999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(TestData.customerDetails(9999L))))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Customer Number 9999 not found."));
    }

    @Test
    void deleteCustomerPropagatesBadRequest() throws Exception {
        when(bankingService.deleteCustomer(9999L))
                .thenReturn(ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Customer does not exist."));

        mockMvc.perform(delete("/customers/9999"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Customer does not exist."));
    }
}
