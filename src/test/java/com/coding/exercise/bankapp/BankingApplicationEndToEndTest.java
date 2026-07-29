package com.coding.exercise.bankapp;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

import com.coding.exercise.bankapp.domain.AccountInformation;
import com.coding.exercise.bankapp.domain.CustomerDetails;
import com.coding.exercise.bankapp.domain.TransferDetails;
import com.coding.exercise.bankapp.testsupport.TestData;

/**
 * Full-stack test over the real HTTP stack: Spring Security 6 basic auth, the SpringDoc 2.x
 * endpoints and the customer -> account -> transfer banking flow persisted through Hibernate 6.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BankingApplicationEndToEndTest {

    // Transactions are read as raw JSON: the entities map date fields with @Temporal(TemporalType.TIME),
    // so txDateTime comes back as a time-only string that Jackson cannot bind to java.util.Date.
    private static final ParameterizedTypeReference<List<Map<String, Object>>> TRANSACTION_LIST =
            new ParameterizedTypeReference<>() {
            };

    @LocalServerPort
    private int port;

    private TestRestTemplate restTemplate;

    @BeforeEach
    void setUp() {
        // Redirects must stay off: findByAccountNumber answers 302 FOUND with the account body.
        restTemplate = new TestRestTemplate(new RestTemplateBuilder()
                .rootUri("http://localhost:" + port + "/bank-api")
                .requestFactory(() -> new SimpleClientHttpRequestFactory() {
                    @Override
                    protected void prepareConnection(HttpURLConnection connection, String httpMethod)
                            throws IOException {
                        super.prepareConnection(connection, httpMethod);
                        connection.setInstanceFollowRedirects(false);
                    }
                }));
    }

    private TestRestTemplate authenticated() {
        return restTemplate.withBasicAuth("bankapp", "changeit");
    }

    @Test
    void apiRequiresBasicAuthentication() {
        assertThat(restTemplate.getForEntity("/customers/all", String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(restTemplate.getForEntity("/accounts/5000", String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(authenticated().getForEntity("/customers/all", String.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void wrongCredentialsAreRejected() {
        assertThat(restTemplate.withBasicAuth("bankapp", "wrong")
                .getForEntity("/customers/all", String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void openApiDocsAndSwaggerUiArePubliclyReachable() {
        ResponseEntity<String> apiDocs = restTemplate.getForEntity("/v3/api-docs", String.class);
        assertThat(apiDocs.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(apiDocs.getBody()).contains("BANKING APPLICATION REST API").contains("/customers/all");

        assertThat(restTemplate.getForEntity("/swagger-ui/index.html", String.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(restTemplate.getForEntity("/h2-console/", String.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void customerAccountAndTransferGoldenPath() {
        Long customerNumber = 2000L;
        Long fromAccount = 6000L;
        Long toAccount = 6001L;
        TestRestTemplate client = authenticated();

        // create the customer
        CustomerDetails newCustomer = TestData.customerDetails(customerNumber);
        assertThat(client.postForEntity("/customers/add", newCustomer, String.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        CustomerDetails created = client.getForObject("/customers/{n}", CustomerDetails.class, customerNumber);
        assertThat(created.getFirstName()).isEqualTo("John");
        assertThat(created.getCustomerAddress().getCity()).isEqualTo("Dallas");
        assertThat(created.getContactDetails().getEmailId()).isEqualTo("john@test.com");

        // open two accounts for that customer
        assertThat(client.postForEntity("/accounts/add/{n}", TestData.accountInformation(fromAccount, 100.0),
                String.class, customerNumber).getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(client.postForEntity("/accounts/add/{n}", TestData.accountInformation(toAccount, 20.0),
                String.class, customerNumber).getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<AccountInformation> fetched =
                client.getForEntity("/accounts/{n}", AccountInformation.class, fromAccount);
        assertThat(fetched.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(fetched.getBody().getAccountBalance()).isEqualTo(100.0);
        assertThat(fetched.getBody().getBankInformation().getBranchName()).isEqualTo("Main Branch");

        // transfer funds
        ResponseEntity<String> transfer = client.exchange("/accounts/transfer/{n}", HttpMethod.PUT,
                new HttpEntity<>(new TransferDetails(fromAccount, toAccount, 30.0)), String.class, customerNumber);
        assertThat(transfer.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(transfer.getBody()).isEqualTo("Success: Amount transferred for Customer Number " + customerNumber);

        // balances moved
        assertThat(client.getForEntity("/accounts/{n}", AccountInformation.class, fromAccount)
                .getBody().getAccountBalance()).isEqualTo(70.0);
        assertThat(client.getForEntity("/accounts/{n}", AccountInformation.class, toAccount)
                .getBody().getAccountBalance()).isEqualTo(50.0);

        // both legs of the transfer were recorded
        List<Map<String, Object>> debits = client
                .exchange("/accounts/transactions/{n}", HttpMethod.GET, null, TRANSACTION_LIST, fromAccount)
                .getBody();
        assertThat(debits).singleElement().satisfies(tx -> {
            assertThat(tx).containsEntry("txType", "DEBIT").containsEntry("txAmount", 30.0);
            assertThat(tx.get("txDateTime")).isNotNull();
        });

        List<Map<String, Object>> credits = client
                .exchange("/accounts/transactions/{n}", HttpMethod.GET, null, TRANSACTION_LIST, toAccount)
                .getBody();
        assertThat(credits).singleElement()
                .satisfies(tx -> assertThat(tx).containsEntry("txType", "CREDIT").containsEntry("txAmount", 30.0));

        // insufficient funds is rejected and leaves balances untouched
        ResponseEntity<String> tooMuch = client.exchange("/accounts/transfer/{n}", HttpMethod.PUT,
                new HttpEntity<>(new TransferDetails(fromAccount, toAccount, 1000.0)), String.class, customerNumber);
        assertThat(tooMuch.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(tooMuch.getBody()).isEqualTo("Insufficient Funds.");
        assertThat(client.getForEntity("/accounts/{n}", AccountInformation.class, fromAccount)
                .getBody().getAccountBalance()).isEqualTo(70.0);

        // update then delete the customer
        CustomerDetails update = TestData.customerDetails(customerNumber);
        update.setFirstName("Jane");
        ResponseEntity<String> updated = client.exchange("/customers/{n}", HttpMethod.PUT,
                new HttpEntity<>(update), String.class, customerNumber);
        assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(client.getForObject("/customers/{n}", CustomerDetails.class, customerNumber).getFirstName())
                .isEqualTo("Jane");

        ResponseEntity<String> deleted = client.exchange("/customers/{n}", HttpMethod.DELETE,
                null, String.class, customerNumber);
        assertThat(deleted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(client.getForEntity("/customers/{n}", String.class, customerNumber).getBody()).isNull();
    }
}
