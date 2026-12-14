package com.ledgerlens;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ledgerlens.ai.HashingEmbeddingClient;
import com.ledgerlens.retrieval.PolicyChunkRepository;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * End-to-end test of the API in local mode against a real PostgreSQL + pgvector (Testcontainers).
 * Runs with `mvn verify`; needs Docker.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class LedgerLensIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
            DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"));

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("ledgerlens.storage.local-dir", () -> System.getProperty("java.io.tmpdir") + "/ledgerlens-it");
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired PolicyChunkRepository chunks;

    String adminToken;
    String analystToken;

    @BeforeAll
    void seedPolicy() {
        UUID doc = UUID.randomUUID();
        jdbc.update("INSERT INTO policy_documents (id, filename, storage_key, status, page_count, chunk_count) "
                + "VALUES (?, 'retail_policy.pdf', 'seed/retail_policy.pdf', 'READY', 9, 3)", doc);
        HashingEmbeddingClient embed = new HashingEmbeddingClient(1024);
        String[][] pages = {
                {"2", "Customers must complete KYC verification with a valid photo identity document before an account is activated."},
                {"3", "The daily transfer limit for retail savings accounts is INR 2,00,000. Transfers above the limit require branch manager approval."},
                {"6", "Where a transfer or cash-out empties the originating account, staff must place the transaction on hold and escalate to the AML desk within 24 hours."},
        };
        int i = 0;
        for (String[] p : pages) {
            chunks.insert(doc, Integer.parseInt(p[0]), i++, p[1], embed.embed(p[1]));
        }
    }

    private String login(String user, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("token").asText();
    }

    @Test
    @Order(1)
    void rejectsAnonymousAndBadPasswords() throws Exception {
        mvc.perform(get("/api/documents")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin\",\"password\":\"wrong\"}")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/chat/health")).andExpect(status().isOk());
    }

    @Test
    @Order(2)
    void adminCreatesAnalystWhoCannotUploadPolicies() throws Exception {
        adminToken = login("admin", "admin12345");
        mvc.perform(post("/api/auth/users").header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"asha\",\"password\":\"analyst-pass-1\",\"role\":\"ANALYST\"}"))
                .andExpect(status().isCreated());
        analystToken = login("asha", "analyst-pass-1");

        var pdf = new MockMultipartFile("file", "x.pdf", "application/pdf", "%PDF-1.4 test".getBytes());
        mvc.perform(multipart("/api/documents").file(pdf).header("Authorization", "Bearer " + analystToken))
                .andExpect(status().isForbidden());
        mvc.perform(multipart("/api/documents").file(pdf).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isAccepted()).andExpect(jsonPath("$.status").value("PENDING"));

        var notPdf = new MockMultipartFile("file", "x.pdf", "application/pdf", "hello".getBytes());
        mvc.perform(multipart("/api/documents").file(notPdf).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(3)
    void answersWithPageCitationAndRefusesOffTopic() throws Exception {
        mvc.perform(post("/api/chat").header("Authorization", "Bearer " + analystToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the daily transfer limit for retail savings accounts?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.found").value(true))
                .andExpect(jsonPath("$.grounded").value(true))
                .andExpect(jsonPath("$.citations[0].page").value(3))
                .andExpect(jsonPath("$.citations[0].filename").value("retail_policy.pdf"));

        mvc.perform(post("/api/chat").header("Authorization", "Bearer " + analystToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Who won the football world cup?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.found").value(false))
                .andExpect(jsonPath("$.citations").isEmpty());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM chat_log WHERE username = 'asha'", Integer.class)).isEqualTo(2);
    }

    @Test
    @Order(4)
    void scoresTransactionsAndExplainsFlagWithPolicy() throws Exception {
        String csv = """
                step,type,amount,nameOrig,oldbalanceOrg,newbalanceOrig,nameDest,oldbalanceDest,newbalanceDest,isFraud,isFlaggedFraud
                1,PAYMENT,9839.64,C1231006815,170136.0,160296.36,M1979787155,0.0,0.0,0,0
                1,TRANSFER,350000.0,C1305486145,350000.0,0.0,C553264065,0.0,0.0,1,0
                """;
        var file = new MockMultipartFile("file", "batch.csv", "text/csv", csv.getBytes());
        String batchJson = mvc.perform(multipart("/api/transactions").file(file).header("Authorization", "Bearer " + analystToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rowCount").value(2))
                .andExpect(jsonPath("$.flaggedCount").value(1))
                .andReturn().getResponse().getContentAsString();
        String batchId = mapper.readTree(batchJson).get("id").asText();

        String flaggedJson = mvc.perform(get("/api/transactions/batches/" + batchId).header("Authorization", "Bearer " + analystToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("TRANSFER"))
                .andReturn().getResponse().getContentAsString();
        JsonNode flagged = mapper.readTree(flaggedJson).get(0);
        assertThat(flagged.get("reasons").toString()).contains("ACCOUNT_DRAINED");

        mvc.perform(post("/api/transactions/" + flagged.get("id").asLong() + "/explain")
                        .header("Authorization", "Bearer " + analystToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.found").value(true))
                .andExpect(jsonPath("$.citations[*].page", hasItem(6)));
    }
}
