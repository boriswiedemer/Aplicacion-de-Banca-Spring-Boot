package com.coding.exercise.bankapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import com.coding.exercise.bankapp.domain.AccountInformation;
import com.coding.exercise.bankapp.domain.CustomerDetails;
import com.coding.exercise.bankapp.domain.TransactionDetails;
import com.coding.exercise.bankapp.domain.TransferDetails;
import com.coding.exercise.bankapp.model.Account;
import com.coding.exercise.bankapp.model.Customer;
import com.coding.exercise.bankapp.model.CustomerAccountXRef;
import com.coding.exercise.bankapp.model.Transaction;
import com.coding.exercise.bankapp.repository.AccountRepository;
import com.coding.exercise.bankapp.repository.CustomerAccountXRefRepository;
import com.coding.exercise.bankapp.repository.CustomerRepository;
import com.coding.exercise.bankapp.repository.TransactionRepository;
import com.coding.exercise.bankapp.service.helper.BankingServiceHelper;
import com.coding.exercise.bankapp.testsupport.TestData;

@ExtendWith(MockitoExtension.class)
class BankingServiceImplTest {

    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private AccountRepository accountRepository;
    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private CustomerAccountXRefRepository custAccXRefRepository;

    private BankingServiceImpl service;

    @BeforeEach
    void setUp() {
        // BankingServiceImpl takes CustomerRepository via constructor and the rest via field injection.
        service = new BankingServiceImpl(customerRepository);
        ReflectionTestUtils.setField(service, "accountRepository", accountRepository);
        ReflectionTestUtils.setField(service, "transactionRepository", transactionRepository);
        ReflectionTestUtils.setField(service, "custAccXRefRepository", custAccXRefRepository);
        ReflectionTestUtils.setField(service, "bankingServiceHelper", new BankingServiceHelper());
    }

    @Test
    void findAllConvertsEveryCustomer() {
        when(customerRepository.findAll())
                .thenReturn(List.of(TestData.customerEntity(1000L), TestData.customerEntity(1001L)));

        List<CustomerDetails> all = service.findAll();

        assertThat(all).extracting(CustomerDetails::getCustomerNumber).containsExactly(1000L, 1001L);
        assertThat(all.get(0).getContactDetails().getEmailId()).isEqualTo("john@test.com");
    }

    @Test
    void findAllReturnsEmptyListWhenNoCustomers() {
        when(customerRepository.findAll()).thenReturn(List.of());

        assertThat(service.findAll()).isEmpty();
    }

    @Test
    void addCustomerSavesEntityWithCreateTimestampAndReturns201() {
        ResponseEntity<Object> response = service.addCustomer(TestData.customerDetails(1000L));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isEqualTo("New Customer created successfully.");

        ArgumentCaptor<Customer> saved = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).save(saved.capture());
        assertThat(saved.getValue().getCustomerNumber()).isEqualTo(1000L);
        assertThat(saved.getValue().getCreateDateTime()).isNotNull();
    }

    @Test
    void findByCustomerNumberReturnsDetailsWhenPresent() {
        when(customerRepository.findByCustomerNumber(1000L))
                .thenReturn(Optional.of(TestData.customerEntity(1000L)));

        CustomerDetails details = service.findByCustomerNumber(1000L);

        assertThat(details).isNotNull();
        assertThat(details.getLastName()).isEqualTo("Doe");
    }

    @Test
    void findByCustomerNumberReturnsNullWhenAbsent() {
        when(customerRepository.findByCustomerNumber(9999L)).thenReturn(Optional.empty());

        assertThat(service.findByCustomerNumber(9999L)).isNull();
    }

    @Test
    void updateCustomerMutatesManagedAddressAndContactInPlace() {
        Customer managed = TestData.customerEntity(1000L);
        when(customerRepository.findByCustomerNumber(1000L)).thenReturn(Optional.of(managed));

        CustomerDetails update = TestData.customerDetails(1000L);
        update.setFirstName("Jane");
        update.setStatus("Inactive");
        update.getContactDetails().setEmailId("jane@test.com");
        update.getCustomerAddress().setCity("Austin");

        ResponseEntity<Object> response = service.updateCustomer(update, 1000L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo("Success: Customer updated.");
        verify(customerRepository).save(managed);
        assertThat(managed.getFirstName()).isEqualTo("Jane");
        assertThat(managed.getStatus()).isEqualTo("Inactive");
        assertThat(managed.getContactDetails().getEmailId()).isEqualTo("jane@test.com");
        assertThat(managed.getCustomerAddress().getCity()).isEqualTo("Austin");
        assertThat(managed.getUpdateDateTime()).isNotNull();
    }

    @Test
    void updateCustomerAttachesAddressAndContactWhenManagedEntityHasNone() {
        Customer managed = Customer.builder().customerNumber(1000L).build();
        when(customerRepository.findByCustomerNumber(1000L)).thenReturn(Optional.of(managed));

        ResponseEntity<Object> response = service.updateCustomer(TestData.customerDetails(1000L), 1000L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(managed.getContactDetails().getEmailId()).isEqualTo("john@test.com");
        assertThat(managed.getCustomerAddress().getCity()).isEqualTo("Dallas");
    }

    @Test
    void updateCustomerKeepsManagedAddressAndContactWhenUpdateOmitsThem() {
        Customer managed = TestData.customerEntity(1000L);
        when(customerRepository.findByCustomerNumber(1000L)).thenReturn(Optional.of(managed));

        // The helper cannot map a payload without contact/address, so stub it to produce a bare entity.
        BankingServiceHelper helperStub = mock(BankingServiceHelper.class);
        when(helperStub.convertToCustomerEntity(any()))
                .thenReturn(Customer.builder().customerNumber(1000L).firstName("Jane").status("Active").build());
        ReflectionTestUtils.setField(service, "bankingServiceHelper", helperStub);

        ResponseEntity<Object> response = service.updateCustomer(TestData.customerDetails(1000L), 1000L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(managed.getFirstName()).isEqualTo("Jane");
        assertThat(managed.getContactDetails().getEmailId()).isEqualTo("john@test.com");
        assertThat(managed.getCustomerAddress().getCity()).isEqualTo("Dallas");
    }

    @Test
    void updateCustomerReturns404WhenCustomerMissing() {
        when(customerRepository.findByCustomerNumber(9999L)).thenReturn(Optional.empty());

        ResponseEntity<Object> response = service.updateCustomer(TestData.customerDetails(9999L), 9999L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isEqualTo("Customer Number 9999 not found.");
        verify(customerRepository, never()).save(any());
    }

    @Test
    void deleteCustomerDeletesWhenPresent() {
        Customer managed = TestData.customerEntity(1000L);
        when(customerRepository.findByCustomerNumber(1000L)).thenReturn(Optional.of(managed));

        ResponseEntity<Object> response = service.deleteCustomer(1000L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo("Success: Customer deleted.");
        verify(customerRepository).delete(managed);
    }

    @Test
    void deleteCustomerReturns400WhenAbsent() {
        when(customerRepository.findByCustomerNumber(9999L)).thenReturn(Optional.empty());

        ResponseEntity<Object> response = service.deleteCustomer(9999L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo("Customer does not exist.");
        verify(customerRepository, never()).delete(any());
    }

    @Test
    void findByAccountNumberReturns302WithAccountWhenPresent() {
        when(accountRepository.findByAccountNumber(5000L))
                .thenReturn(Optional.of(TestData.accountEntity(5000L, 100.0)));

        ResponseEntity<Object> response = service.findByAccountNumber(5000L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(response.getBody()).isInstanceOf(AccountInformation.class);
        assertThat(((AccountInformation) response.getBody()).getAccountBalance()).isEqualTo(100.0);
    }

    @Test
    void findByAccountNumberReturns404WhenAbsent() {
        when(accountRepository.findByAccountNumber(9999L)).thenReturn(Optional.empty());

        ResponseEntity<Object> response = service.findByAccountNumber(9999L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isEqualTo("Account Number 9999 not found.");
    }

    @Test
    void addNewAccountSavesAccountAndCrossReferenceForExistingCustomer() {
        when(customerRepository.findByCustomerNumber(1000L))
                .thenReturn(Optional.of(TestData.customerEntity(1000L)));

        ResponseEntity<Object> response = service.addNewAccount(TestData.accountInformation(5000L, 100.0), 1000L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ArgumentCaptor<Account> account = ArgumentCaptor.forClass(Account.class);
        verify(accountRepository).save(account.capture());
        assertThat(account.getValue().getAccountNumber()).isEqualTo(5000L);
        assertThat(account.getValue().getBankInformation().getBranchName()).isEqualTo("Main Branch");

        ArgumentCaptor<CustomerAccountXRef> xref = ArgumentCaptor.forClass(CustomerAccountXRef.class);
        verify(custAccXRefRepository).save(xref.capture());
        assertThat(xref.getValue().getAccountNumber()).isEqualTo(5000L);
        assertThat(xref.getValue().getCustomerNumber()).isEqualTo(1000L);
    }

    @Test
    void addNewAccountSavesNothingWhenCustomerMissing() {
        when(customerRepository.findByCustomerNumber(9999L)).thenReturn(Optional.empty());

        ResponseEntity<Object> response = service.addNewAccount(TestData.accountInformation(5000L, 100.0), 9999L);

        // Existing behaviour: still reports 201 even though nothing was persisted.
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        verify(accountRepository, never()).save(any());
        verify(custAccXRefRepository, never()).save(any());
    }

    @Test
    void transferDetailsMovesFundsAndWritesDebitAndCreditTransactions() {
        Account from = TestData.accountEntity(5000L, 100.0);
        Account to = TestData.accountEntity(5001L, 20.0);
        when(customerRepository.findByCustomerNumber(1000L))
                .thenReturn(Optional.of(TestData.customerEntity(1000L)));
        when(accountRepository.findByAccountNumber(5000L)).thenReturn(Optional.of(from));
        when(accountRepository.findByAccountNumber(5001L)).thenReturn(Optional.of(to));

        ResponseEntity<Object> response = service.transferDetails(new TransferDetails(5000L, 5001L, 30.0), 1000L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo("Success: Amount transferred for Customer Number 1000");
        assertThat(from.getAccountBalance()).isEqualTo(70.0);
        assertThat(to.getAccountBalance()).isEqualTo(50.0);
        assertThat(from.getUpdateDateTime()).isNotNull();
        assertThat(to.getUpdateDateTime()).isNotNull();
        verify(accountRepository).saveAll(List.of(from, to));

        ArgumentCaptor<Transaction> transactions = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository, times(2)).save(transactions.capture());
        assertThat(transactions.getAllValues())
                .extracting(Transaction::getAccountNumber, Transaction::getTxType, Transaction::getTxAmount)
                .containsExactly(
                        Tuple.tuple(5000L, "DEBIT", 30.0),
                        Tuple.tuple(5001L, "CREDIT", 30.0));
    }

    @Test
    void transferDetailsAllowsTransferOfTheEntireBalance() {
        Account from = TestData.accountEntity(5000L, 30.0);
        Account to = TestData.accountEntity(5001L, 0.0);
        when(customerRepository.findByCustomerNumber(1000L))
                .thenReturn(Optional.of(TestData.customerEntity(1000L)));
        when(accountRepository.findByAccountNumber(5000L)).thenReturn(Optional.of(from));
        when(accountRepository.findByAccountNumber(5001L)).thenReturn(Optional.of(to));

        ResponseEntity<Object> response = service.transferDetails(new TransferDetails(5000L, 5001L, 30.0), 1000L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(from.getAccountBalance()).isZero();
        assertThat(to.getAccountBalance()).isEqualTo(30.0);
    }

    @Test
    void transferDetailsReturns400OnInsufficientFunds() {
        Account from = TestData.accountEntity(5000L, 10.0);
        when(customerRepository.findByCustomerNumber(1000L))
                .thenReturn(Optional.of(TestData.customerEntity(1000L)));
        when(accountRepository.findByAccountNumber(5000L)).thenReturn(Optional.of(from));
        when(accountRepository.findByAccountNumber(5001L))
                .thenReturn(Optional.of(TestData.accountEntity(5001L, 0.0)));

        ResponseEntity<Object> response = service.transferDetails(new TransferDetails(5000L, 5001L, 30.0), 1000L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo("Insufficient Funds.");
        assertThat(from.getAccountBalance()).isEqualTo(10.0);
        verify(accountRepository, never()).saveAll(any());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void transferDetailsReturns404WhenFromAccountMissing() {
        when(customerRepository.findByCustomerNumber(1000L))
                .thenReturn(Optional.of(TestData.customerEntity(1000L)));
        when(accountRepository.findByAccountNumber(5000L)).thenReturn(Optional.empty());

        ResponseEntity<Object> response = service.transferDetails(new TransferDetails(5000L, 5001L, 30.0), 1000L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isEqualTo("From Account Number 5000 not found.");
    }

    @Test
    void transferDetailsReturns404WhenToAccountMissing() {
        when(customerRepository.findByCustomerNumber(1000L))
                .thenReturn(Optional.of(TestData.customerEntity(1000L)));
        when(accountRepository.findByAccountNumber(5000L))
                .thenReturn(Optional.of(TestData.accountEntity(5000L, 100.0)));
        when(accountRepository.findByAccountNumber(5001L)).thenReturn(Optional.empty());

        ResponseEntity<Object> response = service.transferDetails(new TransferDetails(5000L, 5001L, 30.0), 1000L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isEqualTo("To Account Number 5001 not found.");
    }

    @Test
    void transferDetailsReturns404WhenCustomerMissing() {
        when(customerRepository.findByCustomerNumber(9999L)).thenReturn(Optional.empty());

        ResponseEntity<Object> response = service.transferDetails(new TransferDetails(5000L, 5001L, 30.0), 9999L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isEqualTo("Customer Number 9999 not found.");
        verify(accountRepository, never()).findByAccountNumber(any());
    }

    @Test
    void findTransactionsByAccountNumberConvertsEveryTransaction() {
        when(accountRepository.findByAccountNumber(5000L))
                .thenReturn(Optional.of(TestData.accountEntity(5000L, 100.0)));
        when(transactionRepository.findByAccountNumber(5000L)).thenReturn(Optional.of(List.of(
                Transaction.builder().accountNumber(5000L).txAmount(30.0).txType("DEBIT").build(),
                Transaction.builder().accountNumber(5000L).txAmount(10.0).txType("CREDIT").build())));

        List<TransactionDetails> transactions = service.findTransactionsByAccountNumber(5000L);

        assertThat(transactions).extracting(TransactionDetails::getTxType).containsExactly("DEBIT", "CREDIT");
        assertThat(transactions).extracting(TransactionDetails::getTxAmount).containsExactly(30.0, 10.0);
    }

    @Test
    void findTransactionsByAccountNumberReturnsEmptyListWhenNoTransactions() {
        when(accountRepository.findByAccountNumber(5000L))
                .thenReturn(Optional.of(TestData.accountEntity(5000L, 100.0)));
        when(transactionRepository.findByAccountNumber(5000L)).thenReturn(Optional.empty());

        assertThat(service.findTransactionsByAccountNumber(5000L)).isEmpty();
    }

    @Test
    void findTransactionsByAccountNumberReturnsEmptyListWhenAccountMissing() {
        when(accountRepository.findByAccountNumber(9999L)).thenReturn(Optional.empty());

        assertThat(service.findTransactionsByAccountNumber(9999L)).isEmpty();
        verify(transactionRepository, never()).findByAccountNumber(any());
    }
}
