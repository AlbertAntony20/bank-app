package com.example.bank.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.example.bank.jpa.entity.UserEntity;
import com.example.bank.jpa.entity.UserRole;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountConcurrentCreationIntegrationTest {

    private static final int REQUEST_COUNT = 8;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserJpaRepository userRepository;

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
                "Concurrent Test Customer",
                customerId.toLowerCase() + "@example.com",
                null,
                UserRole.CUSTOMER);

        userRepository.saveAndFlush(customer);
    }

    @Test
    void shouldCreateUniqueAccountsThroughConcurrentRestRequests()
            throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(REQUEST_COUNT);

        CountDownLatch ready =
                new CountDownLatch(REQUEST_COUNT);

        CountDownLatch start =
                new CountDownLatch(1);

        List<Future<String>> futures = new ArrayList<>();

        try {

            for (int i = 0; i < REQUEST_COUNT; i++) {

                futures.add(executor.submit(() -> {

                    ready.countDown();

                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException(
                                "Concurrent test start timed out");
                    }

                    MvcResult result = mockMvc.perform(
                            post("/api/v1/accounts")
                                    .header("Authorization", adminAuth)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(accountRequest()))
                            .andReturn();

                    assertEquals(
                            201,
                            result.getResponse().getStatus(),
                            result.getResponse().getContentAsString());

                    JsonNode response = objectMapper.readTree(
                            result.getResponse().getContentAsString());

                    return response.get("accountNumber").asText();
                }));
            }

            assertTrue(
                    ready.await(10, TimeUnit.SECONDS),
                    "Not all requests became ready");

            // Release all requests together.
            start.countDown();

            List<String> accountNumbers = new ArrayList<>();

            for (Future<String> future : futures) {
                accountNumbers.add(
                        future.get(30, TimeUnit.SECONDS));
            }

            // Every request must generate a different account number.
            assertEquals(
                    REQUEST_COUNT,
                    new HashSet<>(accountNumbers).size(),
                    "Duplicate account numbers were generated");

            // Verify all accounts were persisted and are retrievable.
            MvcResult listResult = mockMvc.perform(
                    get("/api/v1/accounts")
                            .header("Authorization", adminAuth)
                            .param("customerId", customerId)
                            .param("page", "0")
                            .param("size", "20"))
                    .andReturn();

            assertEquals(
                    200,
                    listResult.getResponse().getStatus());

            JsonNode page = objectMapper.readTree(
                    listResult.getResponse().getContentAsString());

            assertEquals(
                    REQUEST_COUNT,
                    page.get("totalElements").asInt());

            assertEquals(
                    REQUEST_COUNT,
                    page.get("content").size());

        } finally {

            start.countDown();
            executor.shutdownNow();
        }
    }

    private String accountRequest() {

        return """
                {
                    "customer": {
                        "id": "%s",
                        "name": "Concurrent Test Customer",
                        "email": "%s@example.com"
                    },
                    "accountType": "SAVINGS",
                    "initialDeposit": 1500.00
                }
                """.formatted(
                customerId,
                customerId.toLowerCase());
    }
}