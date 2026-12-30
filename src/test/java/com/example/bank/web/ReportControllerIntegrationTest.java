
package com.example.bank.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.example.bank.jpa.entity.UserEntity;
import com.example.bank.jpa.entity.UserRole;
import com.example.bank.jpa.repository.UserJpaRepository;
import com.example.bank.security.JwtService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReportControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserJpaRepository userRepository;

    @Autowired
    private JwtService jwtService;

    private String adminAuth;
    private String customerId;
    private String firstAccount;
    private String secondAccount;

    @BeforeEach
    void setUp() throws Exception {
        adminAuth = "Bearer " + jwtService.issue("admin@bank.local", "ADMIN");

        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12);

        customerId = "REPORT" + uniqueId;

        userRepository.saveAndFlush(
                new UserEntity(
                        customerId,
                        "Report Test Customer",
                        customerId.toLowerCase() + "@example.com",
                        null,
                        UserRole.CUSTOMER));

        firstAccount = createAccount("SAVINGS", 2000.00);
        secondAccount = createAccount("CURRENT", 5000.00);

        deposit(firstAccount, 500.00);
        deposit(secondAccount, 1000.00);
    }

    @Test
    void shouldReturnPagedHighValueAccounts() throws Exception {

        mockMvc.perform(
                get("/api/v1/reports/high-value")
                        .header("Authorization", adminAuth)
                        .param("threshold", "3000")
                        .param("page", "0")
                        .param("size", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()")
                        .value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.content[*].accountNumber")
                        .value(org.hamcrest.Matchers.hasItem(secondAccount)))
                .andExpect(jsonPath("$.totalElements")
                        .value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
    }

    @Test
    void shouldReturnPagedTopTransactions() throws Exception {

        mockMvc.perform(
                get("/api/v1/reports/top-transactions")
                        .header("Authorization", adminAuth)
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements")
                        .value(org.hamcrest.Matchers.greaterThanOrEqualTo(4)))
                .andExpect(jsonPath("$.content[0].amount")
                        .value(org.hamcrest.Matchers.greaterThanOrEqualTo(2000.00)));
    }

    @Test
    void shouldPreserveLegacyTopTransactionsResponse() throws Exception {

        mockMvc.perform(
                get("/api/v1/reports/top-transactions")
                        .header("Authorization", adminAuth)
                        .param("n", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void shouldRejectInvalidReportPageParameter() throws Exception {

        mockMvc.perform(
                get("/api/v1/reports/high-value")
                        .header("Authorization", adminAuth)
                        .param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAM"));
    }

    private String createAccount(
            String accountType,
            double initialDeposit) throws Exception {

        String request = """
                {
                    "customer": {
                        "id": "%s",
                        "name": "Report Test Customer",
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

        MvcResult result = mockMvc.perform(
                post("/api/v1/accounts")
                        .header("Authorization", adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andReturn();

        return new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(result.getResponse().getContentAsString())
                .get("accountNumber")
                .asText();
    }

    private void deposit(String accountNumber, double amount)
            throws Exception {

        String request = """
                {
                    "accountNumber": "%s",
                    "amount": %s
                }
                """.formatted(accountNumber, amount);

        mockMvc.perform(
                post("/api/v1/transactions/deposit")
                        .header("Authorization", adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk());
    }
}
