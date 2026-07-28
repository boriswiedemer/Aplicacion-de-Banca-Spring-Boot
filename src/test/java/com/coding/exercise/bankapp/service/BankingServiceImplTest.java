package com.coding.exercise.bankapp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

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
import com.coding.exercise.bankapp.domain.AddressDetails;
import com.coding.exercise.bankapp.domain.BankInformation;
import com.coding.exercise.bankapp.domain.ContactDetails;
import com.coding.exercise.bankapp.domain.CustomerDetails;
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

@ExtendWith(MockitoExtension.class)
public class BankingServiceImplTest {

	private static final Long CUSTOMER_NUMBER = 1000L;
	private static final Long FROM_ACCOUNT = 5000L;
	private static final Long TO_ACCOUNT = 5001L;

	@Mock
	private CustomerRepository customerRepository;
	@Mock
	private AccountRepository accountRepository;
	@Mock
	private TransactionRepository transactionRepository;
	@Mock
	private CustomerAccountXRefRepository custAccXRefRepository;
	private final BankingServiceHelper bankingServiceHelper = new BankingServiceHelper();

	private BankingServiceImpl bankingService;

	@BeforeEach
	public void setUp() {
		bankingService = new BankingServiceImpl(customerRepository);
		ReflectionTestUtils.setField(bankingService, "accountRepository", accountRepository);
		ReflectionTestUtils.setField(bankingService, "transactionRepository", transactionRepository);
		ReflectionTestUtils.setField(bankingService, "custAccXRefRepository", custAccXRefRepository);
		ReflectionTestUtils.setField(bankingService, "bankingServiceHelper", bankingServiceHelper);
	}

	private static CustomerDetails customerDetails() {
		return CustomerDetails.builder()
				.firstName("John")
				.middleName("K")
				.lastName("Doe")
				.customerNumber(CUSTOMER_NUMBER)
				.status("A")
				.customerAddress(AddressDetails.builder()
						.address1("1 Main St")
						.address2("Apt 2")
						.city("Dallas")
						.state("TX")
						.zip("75001")
						.country("USA")
						.build())
				.contactDetails(ContactDetails.builder()
						.emailId("john.doe@example.com")
						.homePhone("2140000000")
						.workPhone("2141111111")
						.build())
				.build();
	}

	private static AccountInformation accountInformation(Long accountNumber, Double balance) {
		return AccountInformation.builder()
				.accountNumber(accountNumber)
				.accountStatus("A")
				.accountType("Checking")
				.accountBalance(balance)
				.bankInformation(BankInformation.builder()
						.branchCode(1)
						.branchName("Main Branch")
						.routingNumber(111000025)
						.branchAddress(AddressDetails.builder()
								.address1("2 Bank St")
								.address2("")
								.city("Dallas")
								.state("TX")
								.zip("75001")
								.country("USA")
								.build())
						.build())
				.build();
	}

	private static Account account(Long accountNumber, Double balance) {
		return Account.builder()
				.accountNumber(accountNumber)
				.accountStatus("A")
				.accountType("Checking")
				.accountBalance(balance)
				.build();
	}

	@Test
	public void addCustomerPersistsCustomerAndReturnsCreated() {
		ResponseEntity<Object> response = bankingService.addCustomer(customerDetails());

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);

		ArgumentCaptor<Customer> captor = ArgumentCaptor.forClass(Customer.class);
		verify(customerRepository).save(captor.capture());
		Customer saved = captor.getValue();
		assertThat(saved.getCustomerNumber()).isEqualTo(CUSTOMER_NUMBER);
		assertThat(saved.getFirstName()).isEqualTo("John");
		assertThat(saved.getCreateDateTime()).isNotNull();
	}

	@Test
	public void addNewAccountSavesAccountAndXRefWhenCustomerExists() {
		when(customerRepository.findByCustomerNumber(CUSTOMER_NUMBER))
				.thenReturn(Optional.of(Customer.builder().customerNumber(CUSTOMER_NUMBER).build()));

		ResponseEntity<Object> response = bankingService.addNewAccount(accountInformation(FROM_ACCOUNT, 500d),
				CUSTOMER_NUMBER);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);

		ArgumentCaptor<Account> accountCaptor = ArgumentCaptor.forClass(Account.class);
		verify(accountRepository).save(accountCaptor.capture());
		assertThat(accountCaptor.getValue().getAccountNumber()).isEqualTo(FROM_ACCOUNT);

		ArgumentCaptor<CustomerAccountXRef> xrefCaptor = ArgumentCaptor.forClass(CustomerAccountXRef.class);
		verify(custAccXRefRepository).save(xrefCaptor.capture());
		assertThat(xrefCaptor.getValue().getCustomerNumber()).isEqualTo(CUSTOMER_NUMBER);
		assertThat(xrefCaptor.getValue().getAccountNumber()).isEqualTo(FROM_ACCOUNT);
	}

	@Test
	public void addNewAccountSavesNothingWhenCustomerMissing() {
		when(customerRepository.findByCustomerNumber(CUSTOMER_NUMBER)).thenReturn(Optional.empty());

		bankingService.addNewAccount(accountInformation(FROM_ACCOUNT, 500d), CUSTOMER_NUMBER);

		verify(accountRepository, never()).save(any(Account.class));
		verify(custAccXRefRepository, never()).save(any(CustomerAccountXRef.class));
	}

	@Test
	public void transferDetailsMovesFundsAndRecordsTransactions() {
		Account from = account(FROM_ACCOUNT, 500d);
		Account to = account(TO_ACCOUNT, 100d);

		when(customerRepository.findByCustomerNumber(CUSTOMER_NUMBER))
				.thenReturn(Optional.of(Customer.builder().customerNumber(CUSTOMER_NUMBER).build()));
		when(accountRepository.findByAccountNumber(FROM_ACCOUNT)).thenReturn(Optional.of(from));
		when(accountRepository.findByAccountNumber(TO_ACCOUNT)).thenReturn(Optional.of(to));

		ResponseEntity<Object> response = bankingService
				.transferDetails(new TransferDetails(FROM_ACCOUNT, TO_ACCOUNT, 200d), CUSTOMER_NUMBER);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(from.getAccountBalance()).isEqualTo(300d);
		assertThat(to.getAccountBalance()).isEqualTo(300d);
		verify(accountRepository).saveAll(any());

		ArgumentCaptor<Transaction> txCaptor = ArgumentCaptor.forClass(Transaction.class);
		verify(transactionRepository, times(2)).save(txCaptor.capture());
		assertThat(txCaptor.getAllValues()).extracting(Transaction::getTxType).containsExactly("DEBIT", "CREDIT");
		assertThat(txCaptor.getAllValues()).extracting(Transaction::getAccountNumber)
				.containsExactly(FROM_ACCOUNT, TO_ACCOUNT);
	}

	@Test
	public void transferDetailsRejectsInsufficientFunds() {
		when(customerRepository.findByCustomerNumber(CUSTOMER_NUMBER))
				.thenReturn(Optional.of(Customer.builder().customerNumber(CUSTOMER_NUMBER).build()));
		when(accountRepository.findByAccountNumber(FROM_ACCOUNT)).thenReturn(Optional.of(account(FROM_ACCOUNT, 50d)));
		when(accountRepository.findByAccountNumber(TO_ACCOUNT)).thenReturn(Optional.of(account(TO_ACCOUNT, 100d)));

		ResponseEntity<Object> response = bankingService
				.transferDetails(new TransferDetails(FROM_ACCOUNT, TO_ACCOUNT, 200d), CUSTOMER_NUMBER);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		verify(accountRepository, never()).saveAll(any());
		verify(transactionRepository, never()).save(any(Transaction.class));
	}

	@Test
	public void transferDetailsReturnsNotFoundWhenCustomerMissing() {
		when(customerRepository.findByCustomerNumber(CUSTOMER_NUMBER)).thenReturn(Optional.empty());

		ResponseEntity<Object> response = bankingService
				.transferDetails(new TransferDetails(FROM_ACCOUNT, TO_ACCOUNT, 200d), CUSTOMER_NUMBER);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
		verify(accountRepository, never()).saveAll(any());
	}

	@Test
	public void transferDetailsReturnsNotFoundWhenFromAccountMissing() {
		when(customerRepository.findByCustomerNumber(CUSTOMER_NUMBER))
				.thenReturn(Optional.of(Customer.builder().customerNumber(CUSTOMER_NUMBER).build()));
		when(accountRepository.findByAccountNumber(FROM_ACCOUNT)).thenReturn(Optional.empty());

		ResponseEntity<Object> response = bankingService
				.transferDetails(new TransferDetails(FROM_ACCOUNT, TO_ACCOUNT, 200d), CUSTOMER_NUMBER);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
		verify(transactionRepository, never()).save(any(Transaction.class));
	}
}
