package de.kontower.kontower.account.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * End-to-end MVC tests for {@code POST /accounts} with the real Spring wiring
 * (OpenAccountService, KontoWerk IBAN generator, in-memory repository).
 */
@SpringBootTest
@AutoConfigureMockMvc
class AccountControllerTest {

    private static final String UUID_PATTERN = "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$";
    /** DE + check digits + fictional KontoWerk BLZ 10020030 + branch 001 + 7-digit serial. */
    private static final String KONTOWERK_IBAN_PATTERN = "^DE\\d{2}10020030001\\d{7}$";

    @Autowired
    private MockMvc mockMvc;

    private ResultActions postAccounts(String json) throws Exception {
        return mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String body(UUID customerId) {
        return "{\"customerId\":\"" + customerId + "\"}";
    }

    // --- success ---

    @Test
    void validRequestReturnsCreatedAccount() throws Exception {
        UUID customerId = UUID.randomUUID();

        postAccounts(body(customerId))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.accountId", matchesPattern(UUID_PATTERN)))
                .andExpect(jsonPath("$.customerId").value(customerId.toString()))
                .andExpect(jsonPath("$.iban", matchesPattern(KONTOWERK_IBAN_PATTERN)))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void responseContainsExactlyTheDocumentedFields() throws Exception {
        postAccounts(body(UUID.randomUUID()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.*", hasSize(6)))
                .andExpect(jsonPath("$.accountId").exists())
                .andExpect(jsonPath("$.customerId").exists())
                .andExpect(jsonPath("$.iban").exists())
                .andExpect(jsonPath("$.balance").exists())
                .andExpect(jsonPath("$.currency").exists())
                .andExpect(jsonPath("$.status").exists());
    }

    @Test
    void balanceIsSerializedAsZeroWithTwoDecimals() throws Exception {
        postAccounts(body(UUID.randomUUID()))
                .andExpect(status().isCreated())
                .andExpect(content().string(containsString("\"balance\":0.00")));
    }

    @Test
    void twoRequestsCreateDifferentAccountNumbersAndIbans() throws Exception {
        UUID customerId = UUID.randomUUID();

        String first = postAccounts(body(customerId)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String second = postAccounts(body(customerId)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String firstIban = JsonPath.read(first, "$.iban");
        String secondIban = JsonPath.read(second, "$.iban");
        String firstAccountId = JsonPath.read(first, "$.accountId");
        String secondAccountId = JsonPath.read(second, "$.accountId");

        assertThat(firstIban).isNotEqualTo(secondIban);
        assertThat(firstIban.substring(12)).isNotEqualTo(secondIban.substring(12));
        assertThat(firstAccountId).isNotEqualTo(secondAccountId);
    }

    // --- bad requests ---

    @Test
    void missingCustomerIdReturnsBadRequest() throws Exception {
        postAccounts("{}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void nullCustomerIdReturnsBadRequest() throws Exception {
        postAccounts("{\"customerId\":null}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidUuidReturnsBadRequest() throws Exception {
        postAccounts("{\"customerId\":\"not-a-uuid\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void malformedJsonReturnsBadRequest() throws Exception {
        postAccounts("{\"customerId\":")
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingBodyReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nonJsonContentTypeReturnsUnsupportedMediaType() throws Exception {
        mockMvc.perform(post("/accounts").contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType());
    }

    // --- GET /accounts/{accountId} ---

    @Test
    void getExistingAccountReturnsOkWithAccountJson() throws Exception {
        UUID customerId = UUID.randomUUID();
        String created = postAccounts(body(customerId)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String accountId = JsonPath.read(created, "$.accountId");
        String iban = JsonPath.read(created, "$.iban");

        mockMvc.perform(get("/accounts/{accountId}", accountId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.*", hasSize(6)))
                .andExpect(jsonPath("$.accountId").value(accountId))
                .andExpect(jsonPath("$.customerId").value(customerId.toString()))
                .andExpect(jsonPath("$.iban").value(iban))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(content().string(containsString("\"balance\":0.00")));
    }

    @Test
    void getReturnsSameRepresentationAsPost() throws Exception {
        String created = postAccounts(body(UUID.randomUUID())).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String accountId = JsonPath.read(created, "$.accountId");

        String fetched = mockMvc.perform(get("/accounts/{accountId}", accountId))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(fetched).isEqualTo(created);
    }

    @Test
    void getUnknownAccountReturnsNotFound() throws Exception {
        UUID unknownId = UUID.randomUUID();

        mockMvc.perform(get("/accounts/{accountId}", unknownId))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.detail").value("Account " + unknownId + " was not found"))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void getWithInvalidUuidReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/accounts/{accountId}", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(content().string(not(containsString("Exception"))));
    }

    @Test
    void errorResponseDoesNotExposeInternals() throws Exception {
        postAccounts("{\"customerId\":\"not-a-uuid\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(content().string(not(containsString("jackson"))))
                .andExpect(content().string(not(containsString("Exception"))));
    }
}
