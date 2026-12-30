package com.example.bank.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.example.bank.jpa.entity.UserEntity;
import com.example.bank.jpa.entity.UserRole;
import com.example.bank.jpa.repository.UserJpaRepository;
import com.example.bank.jpa.repository.TransactionJpaRepository;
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
class TransferIdempotencyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserJpaRepository userRepository;

    @Autowired
    private TransactionJpaRepository transactionRepository;

    @Autowired
    private JwtService jwtService;

    private String adminAuth;
    private String customerId;
    private String fromAccount;
    private String toAccount;

    @BeforeEach
    void setUp() throws Exception {
        adminAuth = "Bearer " + jwtService.issue("admin@bank.local", "ADMIN");

        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12);

        customerId = "TRANSFER" + uniqueId;

        userRepository.saveAndFlush(
                new UserEntity(
                        customerId,
                        "Transfer Test Customer",
                        customerId.toLowerCase() + "@example.com",
                        null,
                        UserRole.CUSTOMER));

        fromAccount = createAccount(2000.00);
        toAccount = createAccount(1000.00);
    }

    @Test
    void shouldReplaySameTransferForSameIdempotencyKey()
            throws Exception {

        long beforeCount =
                transactionRepository.countByAccount_AccountNumber(fromAccount)
                + transactionRepository.countByAccount_AccountNumber(toAccount);

        String key = UUID.randomUUID().toString();

        MvcResult first = performTransfer(key, 500.00);

        long afterFirstCount =
                transactionRepository.countByAccount_AccountNumber(fromAccount)
                + transactionRepository.countByAccount_AccountNumber(toAccount);

        MvcResult second = performTransfer(key, 500.00);

        long afterSecondCount =
                transactionRepository.countByAccount_AccountNumber(fromAccount)
                + transactionRepository.countByAccount_AccountNumber(toAccount);

        org.junit.jupiter.api.Assertions.assertEquals(
                2, afterFirstCount - beforeCount);

        org.junit.jupiter.api.Assertions.assertEquals(
                afterFirstCount, afterSecondCount);

        org.junit.jupiter.api.Assertions.assertEquals(
                first.getResponse().getContentAsString(),
                second.getResponse().getContentAsString());

        mockMvc.perform(get("/api/v1/accounts/{number}", fromAccount)
                        .header("Authorization", adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1500.00));

        mockMvc.perform(get("/api/v1/accounts/{number}", toAccount)
                        .header("Authorization", adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1500.00));
    }

    @Test
    void shouldRejectSameKeyWithDifferentTransferRequest()
            throws Exception {

        String key = UUID.randomUUID().toString();

        performTransfer(key, 300.00)
                .getResponse()
                .getContentAsString();

        mockMvc.perform(
                post("/api/v1/transactions/transfer")
                        .header("Authorization", adminAuth)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferRequest(400.00)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/accounts/{number}", fromAccount)
                        .header("Authorization", adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1700.00));
    }

    @Test
    void shouldAllowTransferWithoutIdempotencyKey()
            throws Exception {

        mockMvc.perform(
                post("/api/v1/transactions/transfer")
                        .header("Authorization", adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferRequest(200.00)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/accounts/{number}", fromAccount)
                        .header("Authorization", adminAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1800.00));
    }

    private MvcResult performTransfer(String key, double amount)
            throws Exception {

        return mockMvc.perform(
                post("/api/v1/transactions/transfer")
                        .header("Authorization", adminAuth)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferRequest(amount)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").exists())
                .andExpect(jsonPath("$.to").exists())
                .andReturn();
    }

    private String createAccount(double initialDeposit)
            throws Exception {

        String request = """
                {
                    "customer": {
                        "id": "%s",
                        "name": "Transfer Test Customer",
                        "email": "%s@example.com"
                    },
                    "accountType": "SAVINGS",
                    "initialDeposit": %s
                }
                """.formatted(
                customerId,
                customerId.toLowerCase(),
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

    private String transferRequest(double amount) {

        return """
                {
                    "fromAccount": "%s",
                    "toAccount": "%s",
                    "amount": %s
                }
                """.formatted(fromAccount, toAccount, amount);
    }
}