
package com.example.bank.web;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;

import com.example.bank.jpa.entity.CurrentAccountEntity;
import com.example.bank.jpa.entity.UserEntity;
import com.example.bank.jpa.entity.UserRole;
import com.example.bank.jpa.repository.AccountJpaRepository;
import com.example.bank.jpa.repository.UserJpaRepository;
import com.example.bank.security.JwtService;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserJpaRepository userRepository;

    @Autowired
    private AccountJpaRepository accountRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    private String customerId;
    private String adminAuth;

    @BeforeEach
    void setUp() {
        adminAuth = "Bearer " + jwtService.issue("admin@bank.local", "ADMIN");

        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12);

        customerId = "TEST" + uniqueId;

        UserEntity customer = new UserEntity(
                customerId,
                "Integration Test Customer",
                customerId.toLowerCase() + "@example.com",
                null,
                UserRole.CUSTOMER);

        userRepository.saveAndFlush(customer);
    }

    // TEST 1: Create and retrieve a savings account.

    @Test
    void shouldCreateAndRetrieveSavingsAccount() throws Exception {

        String accountNumber = createAccount("SAVINGS", 1500.00);

        mockMvc.perform(
                get("/api/v1/accounts/{number}", accountNumber)
                        .header("Authorization", adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value(accountNumber))
                .andExpect(jsonPath("$.customerId").value(customerId))
                .andExpect(jsonPath("$.accountType").value("SAVINGS"))
                .andExpect(jsonPath("$.balance").value(1500.00));
    }

    // TEST 2: Retrieve paginated accounts filtered by customer.

    @Test
    void shouldReturnPagedAccountsFilteredByCustomer() throws Exception {

        createAccount("SAVINGS", 2000.00);

        mockMvc.perform(
                get("/api/v1/accounts")
                        .header("Authorization", adminAuth)
                        .param("customerId", customerId)
                        .param("page", "0")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].customerId").value(customerId))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.page").value(0));
    }

    // TEST 3: Reject account creation with zero deposit.

    @Test
    void shouldRejectAccountCreationWithZeroDeposit() throws Exception {

        mockMvc.perform(
                post("/api/v1/accounts")
                        .header("Authorization", adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(accountRequest("SAVINGS", 0.00)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    // TEST 4: Return 404 for an unknown account.

    @Test
    void shouldReturnNotFoundForUnknownAccount() throws Exception {

        mockMvc.perform(
                get("/api/v1/accounts/UNKNOWN")
                        .header("Authorization", adminAuth))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
    }

    // TEST 5: Reject an invalid page parameter.

    @Test
    void shouldRejectInvalidPageParameter() throws Exception {

        mockMvc.perform(
                get("/api/v1/accounts")
                        .header("Authorization", adminAuth)
                        .param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAM"));
    }

    // TEST 6: Update a current account's overdraft limit.

    @Test
    void shouldUpdateCurrentAccountOverdraftLimit() throws Exception {

        String accountNumber = createAccount("CURRENT", 1500.00);

        String patchBody = """
                {
                    "overdraftLimit": 5000.00
                }
                """;

        mockMvc.perform(
                patch("/api/v1/accounts/{number}", accountNumber)
                        .header("Authorization", adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patchBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value(accountNumber))
                .andExpect(jsonPath("$.accountType").value("CURRENT"))
                .andExpect(jsonPath("$.overdraftLimit").value(5000.00));
    }

    // TEST 7: Reject PATCH for a savings account.

    @Test
    void shouldRejectPatchForSavingsAccount() throws Exception {

        String accountNumber = createAccount("SAVINGS", 1500.00);

        String patchBody = """
                {
                    "overdraftLimit": 5000.00
                }
                """;

        mockMvc.perform(
                patch("/api/v1/accounts/{number}", accountNumber)
                        .header("Authorization", adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patchBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    // TEST 8: Reject deletion of an account with a non-zero balance.

    @Test
    void shouldRejectDeletingAccountWithNonZeroBalance() throws Exception {

        String accountNumber = createAccount("CURRENT", 1500.00);

        mockMvc.perform(
                delete("/api/v1/accounts/{number}", accountNumber)
                        .header("Authorization", adminAuth))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(
                get("/api/v1/accounts/{number}", accountNumber)
                        .header("Authorization", adminAuth))
                .andExpect(status().isOk());
    }

    // TEST 9: Reject account creation for an unknown customer.

    @Test
    void shouldRejectOpeningAccountForUnknownCustomer() throws Exception {

        String unknownCustomerId = "MISSING" + UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 8);

        String requestBody = """
                {
                    "customer": {
                        "id": "%s",
                        "name": "Unknown Customer",
                        "email": "unknown@example.com"
                    },
                    "accountType": "SAVINGS",
                    "initialDeposit": 1500.00
                }
                """.formatted(unknownCustomerId);

        mockMvc.perform(
                post("/api/v1/accounts")
                        .header("Authorization", adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    // TEST 10: Reject an update using a stale account version.

    @Test
    void shouldRejectUpdateWhenAccountWasModifiedConcurrently() throws Exception {

        String accountNumber = createAccount("CURRENT", 1500.00);

        CurrentAccountEntity firstSnapshot =
                (CurrentAccountEntity) accountRepository
                        .findById(accountNumber)
                        .orElseThrow();

        CurrentAccountEntity staleSnapshot =
                (CurrentAccountEntity) accountRepository
                        .findById(accountNumber)
                        .orElseThrow();

        firstSnapshot.setOverdraftLimit(
                BigDecimal.valueOf(6000.00));

        accountRepository.saveAndFlush(firstSnapshot);

        staleSnapshot.setOverdraftLimit(
                BigDecimal.valueOf(7000.00));

        assertThrows(
                ObjectOptimisticLockingFailureException.class,
                () -> accountRepository.saveAndFlush(staleSnapshot));
    }

    // HELPER: Create an account and return its account number.

    private String createAccount(
            String accountType,
            double initialDeposit) throws Exception {

        MvcResult result = mockMvc.perform(
                post("/api/v1/accounts")
                        .header("Authorization", adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(accountRequest(accountType, initialDeposit)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode response = objectMapper.readTree(
                result.getResponse().getContentAsString());

        return response.get("accountNumber").asText();
    }

    // HELPER: Build an account creation request.

    private String accountRequest(
            String accountType,
            double initialDeposit) {

        return """
                {
                    "customer": {
                        "id": "%s",
                        "name": "Integration Test Customer",
                        "email": "%s@example.com"
                    },
                    "accountType": "%s",
                    "initialDeposit": %s
                }
                """.formatted(
                customerId,
                customerId.toLowerCase(),
                accountType,
                initialDeposit);
    }
}
