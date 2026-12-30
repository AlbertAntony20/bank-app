package com.example.bank.web;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.bank.jpa.entity.AccountEntity;
import com.example.bank.security.JwtService;
import com.example.bank.service.JpaBankingService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccountOptimisticLockHttpIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @SpyBean
    private JpaBankingService jpaBankingService;

    @Test
    void shouldReturnConflictWhenPatchEncountersOptimisticLockFailure()
            throws Exception {

        String accountNumber = "ACC-HTTP-CONFLICT";
        String adminAuth = "Bearer " + jwtService.issue("admin@bank.local", "ADMIN");

        doThrow(new ObjectOptimisticLockingFailureException(
                AccountEntity.class, accountNumber))
                .when(jpaBankingService)
                .patchAccount(eq(accountNumber), nullable(Double.class));

        mockMvc.perform(
                patch("/api/v1/accounts/{number}", accountNumber)
                        .header("Authorization", adminAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code")
                        .value("CONCURRENT_MODIFICATION"))
                .andExpect(jsonPath("$.message")
                        .value("The account was modified by another operation. Please retry."));
    }
}
