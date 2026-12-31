package com.sigec.bootstrap;

import com.sigec.audit.AuditUnavailableException;
import com.sigec.notification.OutboxUnavailableException;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sigec.shared.DecimalValues;
import com.sigec.shared.IdempotencyConflictException;
import com.sigec.shared.PageQuery;
import com.sigec.shared.StaleVersionException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import java.util.Set;
import java.sql.SQLException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class ApiContractHttpTest {

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ContractProbe())
                .setControllerAdvice(new ApiProblemHandler())
                .addFilters(new CorrelationIdFilter())
                .build();
    }

    @Test
    void problemDetailsIncludeCorrelationIdForInvalidDecimal() throws Exception {
        mvc.perform(post("/api/v1/contract-probe/amount")
                .header(CorrelationIdFilter.HEADER, "demo-001")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":\"0.123456789\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.parseMediaType("application/problem+json")))
                .andExpect(header().string(CorrelationIdFilter.HEADER, "demo-001"))
                .andExpect(jsonPath("$.code").value("INVALID_DECIMAL"))
                .andExpect(jsonPath("$.correlationId").value("demo-001"))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void amountMustBeJsonString() throws Exception {
        mvc.perform(post("/api/v1/contract-probe/amount")
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":1.2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DECIMAL"));
    }

    @Test
    void beanValidationReturnsProblemAndUnsafeCorrelationIsReplaced() throws Exception {
        mvc.perform(post("/api/v1/contract-probe/validated")
                .header(CorrelationIdFilter.HEADER, "invalid\nheader")
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());
    }

    @Test
    void successEchoesCorrelationAndDecimalAsString() throws Exception {
        mvc.perform(post("/api/v1/contract-probe/amount")
                .header(CorrelationIdFilter.HEADER, "demo-002")
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":\"0.00000001\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(CorrelationIdFilter.HEADER, "demo-002"))
                .andExpect(jsonPath("$.amount").value("0.00000001"));
    }

    @Test
    void invalidPageReturnsProblem() throws Exception {
        mvc.perform(get("/api/v1/contract-probe/page").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void concurrencyErrorsUseStableHttpProblems() throws Exception {
        mvc.perform(post("/api/v1/contract-probe/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));
        mvc.perform(post("/api/v1/contract-probe/stale"))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));
    }

    @Test
    void auditFailureDoesNotExposeSqlDetails() throws Exception {
        mvc.perform(post("/api/v1/contract-probe/audit-failure"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AUDIT_UNAVAILABLE"))
                .andExpect(jsonPath("$.detail").value("La commande n'a pas été enregistrée."));
    }

    @Test
    void outboxFailureDoesNotExposeSqlDetails() throws Exception {
        mvc.perform(post("/api/v1/contract-probe/outbox-failure"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("OUTBOX_UNAVAILABLE"))
                .andExpect(jsonPath("$.detail").value("La commande n'a pas été enregistrée."));
    }

    @RestController
    static class ContractProbe {
        @PostMapping("/api/v1/contract-probe/outbox-failure")
        void outboxFailure() {
            throw new OutboxUnavailableException(new SQLException("private database detail"));
        }

        @PostMapping("/api/v1/contract-probe/audit-failure")
        void auditFailure() {
            throw new AuditUnavailableException(new SQLException("private database detail"));
        }

        @PostMapping("/api/v1/contract-probe/conflict")
        void conflict() {
            throw new IdempotencyConflictException();
        }

        @PostMapping("/api/v1/contract-probe/stale")
        void stale() {
            throw new StaleVersionException();
        }

        @GetMapping("/api/v1/contract-probe/page")
        Map<String, Object> page(@RequestParam(defaultValue = "0") int page,
                @RequestParam(defaultValue = "20") int size) {
            PageQuery query = PageQuery.of(page, size, null, Set.of());
            return Map.of("page", query.page(), "size", query.size());
        }

        @PostMapping("/api/v1/contract-probe/amount")
        Map<String, String> amount(@RequestBody Map<String, Object> input) {
            return Map.of("amount", DecimalValues.jsonString(DecimalValues.amountJson(input.get("amount"))));
        }

        @PostMapping("/api/v1/contract-probe/validated")
        Map<String, String> validated(@Valid @RequestBody Reason input) {
            return Map.of("reason", input.reason());
        }
    }

    record Reason(@NotBlank String reason) {
    }
}
