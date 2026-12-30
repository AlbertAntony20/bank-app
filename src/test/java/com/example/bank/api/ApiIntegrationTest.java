package com.example.bank.api;

import com.example.bank.jpa.entity.UserEntity;
import com.example.bank.jpa.entity.UserRole;
import com.example.bank.jpa.repository.UserJpaRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {

    private static final AtomicInteger SEQ = new AtomicInteger(1);

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserJpaRepository users;

    // ───────────────────────────── helpers ─────────────────────────────

    private String nextTag(String prefix) {
        return prefix + "-" + System.currentTimeMillis() + "-" + SEQ.incrementAndGet();
    }

    private String login(String email, String pw) throws Exception {
        var res = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + pw + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return json.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    private String admin()    throws Exception { return login("admin@bank.local",  "admin123"); }
    private String teller()   throws Exception { return login("teller@bank.local", "teller123"); }
    private String customer() throws Exception { return login("alice@mail.com",    "alice123"); }

    private String newSavings(String customerId, String email, double initial) throws Exception {
        // Ensure customer exists (JpaBankingService requires an existing customer row).
        if (!users.existsById(customerId)) {
            users.saveAndFlush(new UserEntity(customerId, "Test User", email, null, UserRole.CUSTOMER));
        }

        var body = """
                {"customer":{"id":"%s","name":"Test User","email":"%s"},
                 "accountType":"SAVINGS","initialDeposit":%s}
                """.formatted(customerId, email, initial);
        var res = mvc.perform(post("/api/v1/accounts")
                        .header("Authorization", "Bearer " + teller())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return json.readTree(res.getResponse().getContentAsString()).get("accountNumber").asText();
    }

    // ───────────────────────────── health ─────────────────────────────

    @Test void healthEndpointIsPublic() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    // ───────────────────────────── auth ─────────────────────────────

    @Test void loginWithValidSeededUser_returnsJwtAndCustomer() throws Exception {
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@bank.local\",\"password\":\"admin123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.customer.role").value("ADMIN"))
                .andExpect(jsonPath("$.customer.email").value("admin@bank.local"));
    }

    @Test void loginWithWrongPassword_returns401() throws Exception {
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@bank.local\",\"password\":\"WRONG\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test void registerNewCustomer_returns201AndCustomerRole() throws Exception {
        var tag = nextTag("REG");
        var body = """
                {"id":"%s","name":"New User","email":"%s@test.local","password":"password123"}
                """.formatted(tag, tag.toLowerCase());
        mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.customer.role").value("CUSTOMER"));
    }

    // ───────────────────────────── auth required ─────────────────────────────

    @Test void accountsEndpointRequiresAuth() throws Exception {
        mvc.perform(get("/api/v1/accounts")).andExpect(status().isUnauthorized());
    }

    @Test void accountsEndpointWithBadToken_returns401() throws Exception {
        mvc.perform(get("/api/v1/accounts").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    // ───────────────────────────── RBAC ─────────────────────────────

    @Test void customerCanReadAccounts() throws Exception {
        mvc.perform(get("/api/v1/accounts").header("Authorization", "Bearer " + customer()))
                .andExpect(status().isOk());
    }

    @Test void customerCannotDeposit() throws Exception {
        var tag = nextTag("RBAC");
        var acc = newSavings(tag, tag.toLowerCase() + "@test.local", 5000);
        mvc.perform(post("/api/v1/transactions/deposit")
                        .header("Authorization", "Bearer " + customer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"" + acc + "\",\"amount\":100}"))
                .andExpect(status().isForbidden());
    }

    @Test void customerCannotDeleteAccount() throws Exception {
        var tag = nextTag("DEL");
        var acc = newSavings(tag, tag.toLowerCase() + "@test.local", 5000);
        mvc.perform(delete("/api/v1/accounts/" + acc)
                        .header("Authorization", "Bearer " + customer()))
                .andExpect(status().isForbidden());
    }

    @Test void customerCannotViewReports() throws Exception {
        mvc.perform(get("/api/v1/reports/totals-by-type")
                        .header("Authorization", "Bearer " + customer()))
                .andExpect(status().isForbidden());
    }

    @Test void tellerCanDepositAndViewReports() throws Exception {
        var tag = nextTag("TEL");
        var acc = newSavings(tag, tag.toLowerCase() + "@test.local", 5000);
        mvc.perform(post("/api/v1/transactions/deposit")
                        .header("Authorization", "Bearer " + teller())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"" + acc + "\",\"amount\":100}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/reports/totals-by-type")
                        .header("Authorization", "Bearer " + teller()))
                .andExpect(status().isOk());
    }

    @Test void tellerCannotDeleteAccount() throws Exception {
        var tag = nextTag("TDEL");
        var acc = newSavings(tag, tag.toLowerCase() + "@test.local", 5000);
        mvc.perform(delete("/api/v1/accounts/" + acc)
                        .header("Authorization", "Bearer " + teller()))
                .andExpect(status().isForbidden());
    }

    // ───────────────────────────── CRUD lifecycle ─────────────────────────────

    @Test void fullAccountLifecycle() throws Exception {
        // create
        var tag = nextTag("LIFE");
        var acc = newSavings(tag, tag.toLowerCase() + "@test.local", 5000);

        // read one
        mvc.perform(get("/api/v1/accounts/" + acc)
                        .header("Authorization", "Bearer " + admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value(acc))
                .andExpect(jsonPath("$.balance").value(5000.0));

        // list paged
        mvc.perform(get("/api/v1/accounts?page=0&size=5")
                        .header("Authorization", "Bearer " + admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());

        // deposit
        mvc.perform(post("/api/v1/transactions/deposit")
                        .header("Authorization", "Bearer " + teller())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"" + acc + "\",\"amount\":500}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account.balance").value(5500.0));

        // statement paged
        mvc.perform(get("/api/v1/accounts/" + acc + "/transactions?page=0&size=10")
                        .header("Authorization", "Bearer " + customer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());

        // DELETE with non-zero balance -> 400
        mvc.perform(delete("/api/v1/accounts/" + acc)
                        .header("Authorization", "Bearer " + admin()))
                .andExpect(status().isBadRequest());
    }

    // ───────────────────────────── edge cases ─────────────────────────────

    @Test void depositNegativeAmount_returns400() throws Exception {
        var tag = nextTag("NEG");
        var acc = newSavings(tag, tag.toLowerCase() + "@test.local", 5000);
        mvc.perform(post("/api/v1/transactions/deposit")
                        .header("Authorization", "Bearer " + teller())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"" + acc + "\",\"amount\":-5}"))
                .andExpect(status().isBadRequest());
    }

    @Test void savingsWithdrawBelowMin_returns422() throws Exception {
        var tag = nextTag("MIN");
        var acc = newSavings(tag, tag.toLowerCase() + "@test.local", 5000);
        mvc.perform(post("/api/v1/transactions/withdraw")
                        .header("Authorization", "Bearer " + teller())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"" + acc + "\",\"amount\":4500}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_FUNDS"));
    }

    @Test void transferToSameAccount_returns400() throws Exception {
        var tag = nextTag("SAME");
        var acc = newSavings(tag, tag.toLowerCase() + "@test.local", 5000);
        mvc.perform(post("/api/v1/transactions/transfer")
                        .header("Authorization", "Bearer " + customer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fromAccount\":\"" + acc + "\",\"toAccount\":\"" + acc + "\",\"amount\":100}"))
                .andExpect(status().isBadRequest());
    }

    @Test void transferWithIdempotencyKey_returnsSameResponseOnRetry() throws Exception {
        var cid = nextTag("IDEM");
        var from = newSavings(cid, cid.toLowerCase() + "@test.local", 5000);
        var to   = newSavings(cid + "-B", (cid + "-B").toLowerCase() + "@test.local", 3000);
        var key  = "idem-test-" + System.currentTimeMillis() + "-" + SEQ.incrementAndGet();
        var body = "{\"fromAccount\":\"" + from + "\",\"toAccount\":\"" + to + "\",\"amount\":200}";

        // first call — succeeds
        mvc.perform(post("/api/v1/transactions/transfer")
                        .header("Authorization", "Bearer " + customer())
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        // retry — same response
        mvc.perform(post("/api/v1/transactions/transfer")
                        .header("Authorization", "Bearer " + customer())
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        // only one debit happened
        mvc.perform(get("/api/v1/accounts/" + from).header("Authorization", "Bearer " + admin()))
                .andExpect(jsonPath("$.balance").value(4800.0));
    }

    @Test void getMissingAccount_returns404() throws Exception {
        mvc.perform(get("/api/v1/accounts/DOES-NOT-EXIST")
                        .header("Authorization", "Bearer " + admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
    }
}
