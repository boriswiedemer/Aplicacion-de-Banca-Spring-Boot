package com.coding.exercise.bankapp.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import com.coding.exercise.bankapp.model.Account;
import com.coding.exercise.bankapp.model.Customer;
import com.coding.exercise.bankapp.model.CustomerAccountXRef;
import com.coding.exercise.bankapp.model.Transaction;
import com.coding.exercise.bankapp.testsupport.TestData;

import jakarta.persistence.EntityManager;

/** Verifies the jakarta.persistence mappings and the derived query methods against H2. */
@DataJpaTest
class BankingRepositoriesTest {

    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private TransactionRepository transactionRepository;
    @Autowired
    private CustomerAccountXRefRepository custAccXRefRepository;
    @Autowired
    private EntityManager entityManager;

    @Test
    void customerIsPersistedWithCascadedAddressAndContact() {
        Customer customer = TestData.customerEntity(1000L);
        customer.setCreateDateTime(new Date());

        customerRepository.save(customer);
        entityManager.flush();
        entityManager.clear();

        Optional<Customer> found = customerRepository.findByCustomerNumber(1000L);
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isNotNull();
        assertThat(found.get().getFirstName()).isEqualTo("John");
        assertThat(found.get().getCustomerAddress().getId()).isNotNull();
        assertThat(found.get().getCustomerAddress().getCity()).isEqualTo("Dallas");
        assertThat(found.get().getContactDetails().getId()).isNotNull();
        assertThat(found.get().getContactDetails().getEmailId()).isEqualTo("john@test.com");
    }

    @Test
    void findByCustomerNumberIsEmptyForUnknownCustomer() {
        assertThat(customerRepository.findByCustomerNumber(4242L)).isEmpty();
    }

    @Test
    void accountIsPersistedWithCascadedBankInfoAndBranchAddress() {
        accountRepository.save(TestData.accountEntity(5000L, 100.0));
        entityManager.flush();
        entityManager.clear();

        Optional<Account> found = accountRepository.findByAccountNumber(5000L);
        assertThat(found).isPresent();
        assertThat(found.get().getAccountBalance()).isEqualTo(100.0);
        assertThat(found.get().getBankInformation().getId()).isNotNull();
        assertThat(found.get().getBankInformation().getBranchAddress().getZip()).isEqualTo("75001");
    }

    @Test
    void findByAccountNumberIsEmptyForUnknownAccount() {
        assertThat(accountRepository.findByAccountNumber(4242L)).isEmpty();
    }

    @Test
    void transactionsAreQueryableByAccountNumber() {
        transactionRepository.save(Transaction.builder()
                .accountNumber(5000L).txType("DEBIT").txAmount(30.0).txDateTime(new Date()).build());
        transactionRepository.save(Transaction.builder()
                .accountNumber(5000L).txType("CREDIT").txAmount(10.0).txDateTime(new Date()).build());
        transactionRepository.save(Transaction.builder()
                .accountNumber(5001L).txType("CREDIT").txAmount(30.0).txDateTime(new Date()).build());
        entityManager.flush();
        entityManager.clear();

        Optional<List<Transaction>> found = transactionRepository.findByAccountNumber(5000L);
        assertThat(found).isPresent();
        assertThat(found.get()).hasSize(2)
                .extracting(Transaction::getTxType).containsExactlyInAnyOrder("DEBIT", "CREDIT");
    }

    @Test
    void customerAccountCrossReferenceIsPersisted() {
        custAccXRefRepository.save(CustomerAccountXRef.builder()
                .customerNumber(1000L)
                .accountNumber(5000L)
                .build());
        entityManager.flush();
        entityManager.clear();

        assertThat(custAccXRefRepository.findAll())
                .singleElement()
                .satisfies(xref -> {
                    assertThat(xref.getId()).isNotNull();
                    assertThat(xref.getCustomerNumber()).isEqualTo(1000L);
                    assertThat(xref.getAccountNumber()).isEqualTo(5000L);
                });
    }
}
