package com.recruit.candidates;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recruit.candidates.repository.CandidateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests through HTTP, service, JPA, Flyway and the (in-memory) database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CandidateApiIntegrationTest {

    private static final String BASE = "/api/v1/candidates";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CandidateRepository repository;

    @BeforeEach
    void cleanDatabase() {
        repository.deleteAll();
    }

    @Test
    void fullCandidateLifecycle() throws Exception {
        long id = create("""
                {"firstName":"Jane","lastName":"Doe","email":"Jane.Doe@Example.com","location":"Berlin",
                 "currentTitle":"Backend Engineer","yearsOfExperience":5,"skills":["Java","Spring"]}
                """);

        mockMvc.perform(get(BASE + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("jane.doe@example.com"))
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.skills", contains("java", "spring")))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.createdAt").exists());

        mockMvc.perform(put(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName":"Jane","lastName":"Doe-Smith","email":"jane.doe@example.com",
                         "yearsOfExperience":6,"status":"SCREENING","skills":["kotlin"]}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").value("Doe-Smith"))
                .andExpect(jsonPath("$.location").doesNotExist())
                .andExpect(jsonPath("$.skills", contains("kotlin")))
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(patch(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INTERVIEWING\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INTERVIEWING"))
                .andExpect(jsonPath("$.lastName").value("Doe-Smith"))
                .andExpect(jsonPath("$.skills", contains("kotlin")));

        mockMvc.perform(delete(BASE + "/" + id)).andExpect(status().isNoContent());
        mockMvc.perform(get(BASE + "/" + id)).andExpect(status().isNotFound());
        mockMvc.perform(delete(BASE + "/" + id)).andExpect(status().isNotFound());
        assertThat(repository.count()).isZero();
    }

    @Test
    void duplicateEmailIsRejectedCaseInsensitively() throws Exception {
        create("""
                {"firstName":"Jane","lastName":"Doe","email":"jane@example.com"}
                """);

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName":"Other","lastName":"Person","email":"JANE@EXAMPLE.COM"}
                        """))
                .andExpect(status().isConflict());
    }

    @Test
    void updatingToAnotherCandidatesEmailIsRejected() throws Exception {
        create("""
                {"firstName":"Jane","lastName":"Doe","email":"jane@example.com"}
                """);
        long johnId = create("""
                {"firstName":"John","lastName":"Roe","email":"john@example.com"}
                """);

        mockMvc.perform(patch(BASE + "/" + johnId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"jane@example.com\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void searchFiltersSortsAndPaginates() throws Exception {
        create("""
                {"firstName":"Alice","lastName":"Smith","email":"alice@example.com","location":"Berlin",
                 "yearsOfExperience":6,"status":"SCREENING","skills":["java","sql"]}
                """);
        create("""
                {"firstName":"Bob","lastName":"Jones","email":"bob@example.com","location":"Berlin",
                 "yearsOfExperience":3,"status":"SCREENING","skills":["java"]}
                """);
        create("""
                {"firstName":"Carol","lastName":"Adams","email":"carol@example.com","location":"Paris",
                 "yearsOfExperience":8,"status":"NEW","skills":["java","sql"]}
                """);

        mockMvc.perform(get(BASE)
                        .param("skills", "JAVA")
                        .param("status", "SCREENING,NEW")
                        .param("sort", "lastName,asc")
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].firstName", contains("Carol", "Bob")))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.size").value(2));

        mockMvc.perform(get(BASE)
                        .param("location", "berlin")
                        .param("skills", "sql")
                        .param("minExperience", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].firstName", contains("Alice")));
    }

    @Test
    void searchRejectsUnsupportedSortField() throws Exception {
        mockMvc.perform(get(BASE).param("sort", "skills,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"));
    }

    @Test
    void pageSizeIsCappedAt100() throws Exception {
        mockMvc.perform(get(BASE).param("size", "10000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void patchWithBlankNameIsRejected() throws Exception {
        long id = create("""
                {"firstName":"Jane","lastName":"Doe","email":"jane@example.com"}
                """);

        mockMvc.perform(patch(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("firstName"));
    }

    private long create(String json) throws Exception {
        String body = mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(body);
        return node.get("id").asLong();
    }
}
