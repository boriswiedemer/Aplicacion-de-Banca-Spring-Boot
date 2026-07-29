package com.coding.exercise.bankapp.testsupport;

import com.coding.exercise.bankapp.domain.AccountInformation;
import com.coding.exercise.bankapp.domain.AddressDetails;
import com.coding.exercise.bankapp.domain.BankInformation;
import com.coding.exercise.bankapp.domain.ContactDetails;
import com.coding.exercise.bankapp.domain.CustomerDetails;
import com.coding.exercise.bankapp.model.Account;
import com.coding.exercise.bankapp.model.Address;
import com.coding.exercise.bankapp.model.BankInfo;
import com.coding.exercise.bankapp.model.Contact;
import com.coding.exercise.bankapp.model.Customer;

/** Builders for the entity/DTO graphs used across the tests. */
public final class TestData {

    private TestData() {
    }

    public static Address addressEntity() {
        return Address.builder()
                .address1("1 Main St")
                .address2("Apt 2")
                .city("Dallas")
                .state("TX")
                .zip("75001")
                .country("USA")
                .build();
    }

    public static AddressDetails addressDetails() {
        return AddressDetails.builder()
                .address1("1 Main St")
                .address2("Apt 2")
                .city("Dallas")
                .state("TX")
                .zip("75001")
                .country("USA")
                .build();
    }

    public static Contact contactEntity() {
        return Contact.builder()
                .emailId("john@test.com")
                .homePhone("111-111-1111")
                .workPhone("222-222-2222")
                .build();
    }

    public static ContactDetails contactDetails() {
        return ContactDetails.builder()
                .emailId("john@test.com")
                .homePhone("111-111-1111")
                .workPhone("222-222-2222")
                .build();
    }

    public static Customer customerEntity(Long customerNumber) {
        return Customer.builder()
                .firstName("John")
                .middleName("Q")
                .lastName("Doe")
                .customerNumber(customerNumber)
                .status("Active")
                .customerAddress(addressEntity())
                .contactDetails(contactEntity())
                .build();
    }

    public static CustomerDetails customerDetails(Long customerNumber) {
        return CustomerDetails.builder()
                .firstName("John")
                .middleName("Q")
                .lastName("Doe")
                .customerNumber(customerNumber)
                .status("Active")
                .customerAddress(addressDetails())
                .contactDetails(contactDetails())
                .build();
    }

    public static BankInfo bankInfoEntity() {
        return BankInfo.builder()
                .branchName("Main Branch")
                .branchCode(10)
                .routingNumber(123456)
                .branchAddress(addressEntity())
                .build();
    }

    public static BankInformation bankInformation() {
        return BankInformation.builder()
                .branchName("Main Branch")
                .branchCode(10)
                .routingNumber(123456)
                .branchAddress(addressDetails())
                .build();
    }

    public static Account accountEntity(Long accountNumber, Double balance) {
        return Account.builder()
                .accountNumber(accountNumber)
                .accountBalance(balance)
                .accountStatus("Active")
                .accountType("Checking")
                .bankInformation(bankInfoEntity())
                .build();
    }

    public static AccountInformation accountInformation(Long accountNumber, Double balance) {
        return AccountInformation.builder()
                .accountNumber(accountNumber)
                .accountBalance(balance)
                .accountStatus("Active")
                .accountType("Checking")
                .bankInformation(bankInformation())
                .build();
    }
}
