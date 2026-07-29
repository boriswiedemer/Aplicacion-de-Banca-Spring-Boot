package com.coding.exercise.bankapp.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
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

import com.coding.exercise.bankapp.domain.AccountInformation;
import com.coding.exercise.bankapp.domain.TransactionDetails;
import com.coding.exercise.bankapp.domain.TransferDetails;
import com.coding.exercise.bankapp.service.BankingServiceImpl;
import com.coding.exercise.bankapp.testsupport.TestData;
import com.fasterxml.jackson.databind.ObjectMapper;

@WebMvcTest(AccountController.class)
@AutoConfigureMockMvc(addFilters = false)
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private BankingServiceImpl bankingService;

    @Test
    void getByAccountNumberReturnsAccountJsonWithServiceStatus() throws Exception {
        when(bankingService.findByAccountNumber(5000L)).thenReturn(
                ResponseEntity.status(HttpStatus.FOUND).body(TestData.accountInformation(5000L, 100.0)));

        mockMvc.perform(get("/accounts/5000"))
                .andExpect(status().isFound())
                .andExpect(jsonPath("$.accountNumber").value(5000))
                .andExpect(jsonPath("$.accountBalance").value(100.0))
                .andExpect(jsonPath("$.bankInformation.branchName").value("Main Branch"));

        verify(bankingService).findByAccountNumber(5000L);
    }

    @Test
    void getByAccountNumberPropagatesNotFound() throws Exception {
        when(bankingService.findByAccountNumber(9999L))
                .thenReturn(ResponseEntity.status(HttpStatus.NOT_FOUND).body("Account Number 9999 not found."));

        mockMvc.perform(get("/accounts/9999"))
                .andExpect(status().isNotFound())
                .andExpect(content().string("Account Number 9999 not found."));
    }

    @Test
    void addNewAccountDeserialisesPayloadAndCustomerNumber() throws Exception {
        when(bankingService.addNewAccount(any(AccountInformation.class), eq(1000L)))
                .thenReturn(ResponseEntity.status(HttpStatus.CREATED).body("New Account created successfully."));

        mockMvc.perform(post("/accounts/add/1000")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(TestData.accountInformation(5000L, 100.0))))
                .andExpect(status().isCreated())
                .andExpect(content().string("New Account created successfully."));

        ArgumentCaptor<AccountInformation> captor = ArgumentCaptor.forClass(AccountInformation.class);
        verify(bankingService).addNewAccount(captor.capture(), eq(1000L));
        assertThat(captor.getValue().getAccountNumber()).isEqualTo(5000L);
        assertThat(captor.getValue().getBankInformation().getRoutingNumber()).isEqualTo(123456);
    }

    @Test
    void transferDetailsDeserialisesTransferPayload() throws Exception {
        when(bankingService.transferDetails(any(TransferDetails.class), eq(1000L)))
                .thenReturn(ResponseEntity.ok("Success: Amount transferred for Customer Number 1000"));

        mockMvc.perform(put("/accounts/transfer/1000")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TransferDetails(5000L, 5001L, 30.0))))
                .andExpect(status().isOk())
                .andExpect(content().string("Success: Amount transferred for Customer Number 1000"));

        ArgumentCaptor<TransferDetails> captor = ArgumentCaptor.forClass(TransferDetails.class);
        verify(bankingService).transferDetails(captor.capture(), eq(1000L));
        assertThat(captor.getValue().getFromAccountNumber()).isEqualTo(5000L);
        assertThat(captor.getValue().getToAccountNumber()).isEqualTo(5001L);
        assertThat(captor.getValue().getTransferAmount()).isEqualTo(30.0);
    }

    @Test
    void transferDetailsPropagatesInsufficientFunds() throws Exception {
        when(bankingService.transferDetails(any(TransferDetails.class), eq(1000L)))
                .thenReturn(ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Insufficient Funds."));

        mockMvc.perform(put("/accounts/transfer/1000")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TransferDetails(5000L, 5001L, 30.0))))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Insufficient Funds."));
    }

    @Test
    void getTransactionByAccountNumberReturnsJsonArray() throws Exception {
        when(bankingService.findTransactionsByAccountNumber(5000L)).thenReturn(List.of(
                TransactionDetails.builder().accountNumber(5000L).txType("DEBIT").txAmount(30.0).build(),
                TransactionDetails.builder().accountNumber(5000L).txType("CREDIT").txAmount(10.0).build()));

        mockMvc.perform(get("/accounts/transactions/5000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].txType").value("DEBIT"))
                .andExpect(jsonPath("$[0].txAmount").value(30.0))
                .andExpect(jsonPath("$[1].txType").value("CREDIT"));
    }
}
