package com.example.bank.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.bank.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.UUID;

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
class SecurityRbacIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldAllowPublicEndpointsWithoutAuth() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void shouldRejectUnauthenticatedRequestsWith401() throws Exception {
        mockMvc.perform(get("/api/v1/accounts")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/accounts/ACC1001")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/accounts/ACC1001/transactions")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/accounts").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/v1/accounts/ACC1001").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/accounts/ACC1001")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/accounts/ACC1001/interest")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/transactions/deposit").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/transactions/withdraw").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/transactions/transfer").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/reports/totals-by-type")).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRegisterLoginAndRejectBadCredentialsAndTamperedOrExpiredTokens() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String id = "REG" + suffix;
        String email = "reg" + suffix + "@mail.com";
        String registerBody = """
                {"id":"%s","name":"Test User","email":"%s","password":"password123"}
                """.formatted(id, email);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.customer.id").value(id))
                .andExpect(jsonPath("$.customer.email").value(email))
                .andExpect(jsonPath("$.customer.role").value("CUSTOMER"));

        // Duplicate email -> 409
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isConflict());

        // Wrong password -> 401
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@bank.local","password":"WRONG"}
                                """))
                .andExpect(status().isUnauthorized());

        // Tampered token -> 401
        String adminToken = loginAndGetToken("admin@bank.local", "admin123");
        String tampered = adminToken.substring(0, adminToken.length() - 1)
                + (adminToken.endsWith("X") ? "Y" : "X");
        mockMvc.perform(get("/api/v1/accounts")
                        .header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized());

        // Expired token -> 401
        JwtService expiredJwt = new JwtService(
                "change-me-in-prod-0123456789abcdef0123456789abcdef", -1);
        String expiredToken = expiredJwt.issue("admin@bank.local", "ADMIN");
        mockMvc.perform(get("/api/v1/accounts")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldEnforceFullRbacMatrixAcrossSeededRoles() throws Exception {
        String adminToken = loginAndGetToken("admin@bank.local", "admin123");
        String tellerToken = loginAndGetToken("teller@bank.local", "teller123");
        String customerToken = loginAndGetToken("alice@mail.com", "alice123");

        String fromAcc = createAccount(tellerToken, "C001", "Alice Johnson", "alice@mail.com", "CURRENT", 2000.0);
        String toAcc = createAccount(adminToken, "C001", "Alice Johnson", "alice@mail.com", "SAVINGS", 1500.0);
        String deletableAcc = createAccount(tellerToken, "C001", "Alice Johnson", "alice@mail.com", "CURRENT", 100.0);

        // CUSTOMER: read + transfer allowed; mutations + reports forbidden (403)
        mockMvc.perform(get("/api/v1/accounts").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/accounts/{n}", fromAcc).header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/accounts/{n}/transactions", fromAcc).header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/transactions/transfer")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromAccount":"%s","toAccount":"%s","amount":50}
                                """.formatted(fromAcc, toAcc)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/accounts")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customer": {"id":"C001","name":"Alice Johnson","email":"alice@mail.com"},
                                  "accountType": "SAVINGS",
                                  "initialDeposit": 1500
                                }
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/accounts/{n}", fromAcc)
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"overdraftLimit":500}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/accounts/{n}", deletableAcc)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/accounts/{n}/interest", toAcc)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/transactions/deposit")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountNumber":"%s","amount":100}
                                """.formatted(fromAcc)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/transactions/withdraw")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountNumber":"%s","amount":100}
                                """.formatted(fromAcc)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/totals-by-type")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/deposits-by-type")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/high-value")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/top-transactions")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/top-customers")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        // TELLER: deposit, withdraw, patch, interest, reports allowed; delete forbidden (403)
        mockMvc.perform(post("/api/v1/transactions/deposit")
                        .header("Authorization", "Bearer " + tellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountNumber":"%s","amount":100}
                                """.formatted(fromAcc)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/transactions/withdraw")
                        .header("Authorization", "Bearer " + tellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountNumber":"%s","amount":100}
                                """.formatted(deletableAcc)))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/accounts/{n}", fromAcc)
                        .header("Authorization", "Bearer " + tellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"overdraftLimit":1000}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/accounts/{n}/interest", toAcc)
                        .header("Authorization", "Bearer " + tellerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/reports/totals-by-type")
                        .header("Authorization", "Bearer " + tellerToken))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/accounts/{n}", deletableAcc)
                        .header("Authorization", "Bearer " + tellerToken))
                .andExpect(status().isForbidden());

        // ADMIN: reports and delete allowed
        mockMvc.perform(get("/api/v1/reports/totals-by-type")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/accounts/{n}", deletableAcc)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    private String createAccount(String token, String customerId, String name, String email,
                                 String type, double initialDeposit) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/accounts")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customer": {"id":"%s","name":"%s","email":"%s"},
                                  "accountType": "%s",
                                  "initialDeposit": %s
                                }
                                """.formatted(customerId, name, email, type, initialDeposit)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("accountNumber").asText();
    }
}
