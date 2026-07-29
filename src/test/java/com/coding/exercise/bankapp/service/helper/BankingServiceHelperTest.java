package com.coding.exercise.bankapp.service.helper;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Date;

import org.junit.jupiter.api.Test;

import com.coding.exercise.bankapp.domain.AccountInformation;
import com.coding.exercise.bankapp.domain.AddressDetails;
import com.coding.exercise.bankapp.domain.BankInformation;
import com.coding.exercise.bankapp.domain.ContactDetails;
import com.coding.exercise.bankapp.domain.CustomerDetails;
import com.coding.exercise.bankapp.domain.TransactionDetails;
import com.coding.exercise.bankapp.domain.TransferDetails;
import com.coding.exercise.bankapp.model.Account;
import com.coding.exercise.bankapp.model.Address;
import com.coding.exercise.bankapp.model.BankInfo;
import com.coding.exercise.bankapp.model.Contact;
import com.coding.exercise.bankapp.model.Customer;
import com.coding.exercise.bankapp.model.Transaction;
import com.coding.exercise.bankapp.testsupport.TestData;

class BankingServiceHelperTest {

    private final BankingServiceHelper helper = new BankingServiceHelper();

    @Test
    void convertToCustomerDomainMapsNestedAddressAndContact() {
        Customer customer = TestData.customerEntity(1000L);

        CustomerDetails details = helper.convertToCustomerDomain(customer);

        assertThat(details.getCustomerNumber()).isEqualTo(1000L);
        assertThat(details.getFirstName()).isEqualTo("John");
        assertThat(details.getMiddleName()).isEqualTo("Q");
        assertThat(details.getLastName()).isEqualTo("Doe");
        assertThat(details.getStatus()).isEqualTo("Active");
        assertThat(details.getContactDetails().getEmailId()).isEqualTo("john@test.com");
        assertThat(details.getContactDetails().getHomePhone()).isEqualTo("111-111-1111");
        assertThat(details.getContactDetails().getWorkPhone()).isEqualTo("222-222-2222");
        assertThat(details.getCustomerAddress().getAddress1()).isEqualTo("1 Main St");
        assertThat(details.getCustomerAddress().getCity()).isEqualTo("Dallas");
        assertThat(details.getCustomerAddress().getCountry()).isEqualTo("USA");
    }

    @Test
    void convertToCustomerEntityMapsNestedAddressAndContact() {
        CustomerDetails details = TestData.customerDetails(1001L);

        Customer customer = helper.convertToCustomerEntity(details);

        assertThat(customer.getCustomerNumber()).isEqualTo(1001L);
        assertThat(customer.getFirstName()).isEqualTo("John");
        assertThat(customer.getLastName()).isEqualTo("Doe");
        assertThat(customer.getContactDetails().getEmailId()).isEqualTo("john@test.com");
        assertThat(customer.getCustomerAddress().getZip()).isEqualTo("75001");
        assertThat(customer.getId()).isNull();
    }

    @Test
    void customerConversionRoundTripPreservesValues() {
        CustomerDetails original = TestData.customerDetails(1002L);

        CustomerDetails roundTripped = helper.convertToCustomerDomain(helper.convertToCustomerEntity(original));

        assertThat(roundTripped.getCustomerNumber()).isEqualTo(original.getCustomerNumber());
        assertThat(roundTripped.getFirstName()).isEqualTo(original.getFirstName());
        assertThat(roundTripped.getContactDetails().getWorkPhone())
                .isEqualTo(original.getContactDetails().getWorkPhone());
        assertThat(roundTripped.getCustomerAddress().getState())
                .isEqualTo(original.getCustomerAddress().getState());
    }

    @Test
    void convertToAccountDomainMapsBankInformation() {
        Account account = TestData.accountEntity(5000L, 250.0);

        AccountInformation info = helper.convertToAccountDomain(account);

        assertThat(info.getAccountNumber()).isEqualTo(5000L);
        assertThat(info.getAccountBalance()).isEqualTo(250.0);
        assertThat(info.getAccountType()).isEqualTo("Checking");
        assertThat(info.getAccountStatus()).isEqualTo("Active");
        assertThat(info.getBankInformation().getBranchName()).isEqualTo("Main Branch");
        assertThat(info.getBankInformation().getBranchCode()).isEqualTo(10);
        assertThat(info.getBankInformation().getRoutingNumber()).isEqualTo(123456);
        assertThat(info.getBankInformation().getBranchAddress().getCity()).isEqualTo("Dallas");
    }

    @Test
    void accountConversionRoundTripPreservesValues() {
        AccountInformation original = TestData.accountInformation(5001L, 75.5);

        AccountInformation roundTripped = helper.convertToAccountDomain(helper.convertToAccountEntity(original));

        assertThat(roundTripped.getAccountNumber()).isEqualTo(5001L);
        assertThat(roundTripped.getAccountBalance()).isEqualTo(75.5);
        assertThat(roundTripped.getBankInformation().getBranchAddress().getZip())
                .isEqualTo(original.getBankInformation().getBranchAddress().getZip());
    }

    @Test
    void addressAndContactConvertBothWays() {
        AddressDetails addressDetails = helper.convertToAddressDomain(TestData.addressEntity());
        Address address = helper.convertToAddressEntity(addressDetails);
        assertThat(address.getAddress1()).isEqualTo("1 Main St");
        assertThat(address.getAddress2()).isEqualTo("Apt 2");
        assertThat(address.getState()).isEqualTo("TX");

        ContactDetails contactDetails = helper.convertToContactDomain(TestData.contactEntity());
        Contact contact = helper.convertToContactEntity(contactDetails);
        assertThat(contact.getEmailId()).isEqualTo("john@test.com");
        assertThat(contact.getHomePhone()).isEqualTo("111-111-1111");
    }

    @Test
    void bankInfoConvertsBothWays() {
        BankInformation bankInformation = helper.convertToBankInfoDomain(TestData.bankInfoEntity());
        BankInfo bankInfo = helper.convertToBankInfoEntity(bankInformation);

        assertThat(bankInfo.getBranchName()).isEqualTo("Main Branch");
        assertThat(bankInfo.getBranchCode()).isEqualTo(10);
        assertThat(bankInfo.getRoutingNumber()).isEqualTo(123456);
        assertThat(bankInfo.getBranchAddress().getCity()).isEqualTo("Dallas");
    }

    @Test
    void transactionConvertsBothWays() {
        Date txDateTime = new Date();
        Transaction transaction = Transaction.builder()
                .accountNumber(5000L)
                .txAmount(20.0)
                .txType("DEBIT")
                .txDateTime(txDateTime)
                .build();

        TransactionDetails details = helper.convertToTransactionDomain(transaction);
        assertThat(details.getAccountNumber()).isEqualTo(5000L);
        assertThat(details.getTxAmount()).isEqualTo(20.0);
        assertThat(details.getTxType()).isEqualTo("DEBIT");
        assertThat(details.getTxDateTime()).isEqualTo(txDateTime);

        Transaction backToEntity = helper.convertToTransactionEntity(details);
        assertThat(backToEntity.getAccountNumber()).isEqualTo(5000L);
        assertThat(backToEntity.getTxType()).isEqualTo("DEBIT");
        assertThat(backToEntity.getTxDateTime()).isEqualTo(txDateTime);
    }

    @Test
    void createTransactionUsesTransferAmountAndGivenTypeAndStampsTime() {
        TransferDetails transferDetails = new TransferDetails(5000L, 5001L, 30.0);
        Date before = new Date();

        Transaction transaction = helper.createTransaction(transferDetails, 5000L, "DEBIT");

        assertThat(transaction.getAccountNumber()).isEqualTo(5000L);
        assertThat(transaction.getTxAmount()).isEqualTo(30.0);
        assertThat(transaction.getTxType()).isEqualTo("DEBIT");
        assertThat(transaction.getTxDateTime()).isAfterOrEqualTo(before).isBeforeOrEqualTo(new Date());
    }
}
