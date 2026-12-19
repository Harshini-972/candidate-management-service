package com.recruit.candidates.api;

import com.recruit.candidates.api.dto.CandidateResponse;
import com.recruit.candidates.config.RequestCorrelationFilter;
import com.recruit.candidates.domain.CandidateStatus;
import com.recruit.candidates.exception.CandidateNotFoundException;
import com.recruit.candidates.exception.DuplicateEmailException;
import com.recruit.candidates.service.CandidateService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web-layer tests: request validation, HTTP status codes and the error contract, with the service mocked.
 */
@WebMvcTest(CandidateController.class)
class CandidateControllerTest {

    private static final String VALID_BODY = """
            {"firstName":"Jane","lastName":"Doe","email":"jane@example.com","yearsOfExperience":4,"skills":["java"]}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CandidateService service;

    @Test
    void createReturns201WithLocationHeader() throws Exception {
        when(service.create(any())).thenReturn(response(15L));

        mockMvc.perform(post("/api/v1/candidates").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/candidates/15"))
                .andExpect(jsonPath("$.id").value(15));
    }

    @Test
    void createWithInvalidFieldsReturns400WithFieldErrors() throws Exception {
        String body = """
                {"firstName":"","lastName":"Doe","email":"not-an-email","yearsOfExperience":-1}
                """;

        mockMvc.perform(post("/api/v1/candidates").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("firstName")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("email")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("yearsOfExperience")))
                .andExpect(jsonPath("$.requestId").exists());
        verifyNoInteractions(service);
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/api/v1/candidates").contentType(MediaType.APPLICATION_JSON).content("{\"firstName\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Malformed JSON request body"));
    }

    @Test
    void invalidEnumInBodyReturns400NamingTheField() throws Exception {
        String body = """
                {"firstName":"Jane","lastName":"Doe","email":"jane@example.com","status":"PROMOTED"}
                """;

        mockMvc.perform(post("/api/v1/candidates").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid value for field 'status'"));
    }

    @Test
    void duplicateEmailReturns409() throws Exception {
        when(service.create(any())).thenThrow(new DuplicateEmailException());

        mockMvc.perform(post("/api/v1/candidates").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Duplicate candidate"));
    }

    @Test
    void unknownIdReturns404() throws Exception {
        when(service.get(99L)).thenThrow(new CandidateNotFoundException(99L));

        mockMvc.perform(get("/api/v1/candidates/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.instance").value("/api/v1/candidates/99"));
    }

    @Test
    void nonNumericIdReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/candidates/abc"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void searchWithUnknownStatusReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/candidates").param("status", "PROMOTED"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("status"));
        verifyNoInteractions(service);
    }

    @Test
    void searchWithInvertedExperienceRangeReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/candidates").param("minExperience", "10").param("maxExperience", "2"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message")
                        .value("minExperience must be less than or equal to maxExperience"));
        verifyNoInteractions(service);
    }

    @Test
    void wellFormedRequestIdIsEchoedAndMalformedOneIsReplaced() throws Exception {
        when(service.get(eq(1L))).thenReturn(response(1L));

        mockMvc.perform(get("/api/v1/candidates/1").header(RequestCorrelationFilter.HEADER, "abc-123"))
                .andExpect(header().string(RequestCorrelationFilter.HEADER, "abc-123"));

        mockMvc.perform(get("/api/v1/candidates/1").header(RequestCorrelationFilter.HEADER, "bad\nvalue"))
                .andExpect(header().string(RequestCorrelationFilter.HEADER,
                        matchesPattern("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")));
    }

    private static CandidateResponse response(Long id) {
        Instant now = Instant.now();
        return new CandidateResponse(id, "Jane", "Doe", "jane@example.com", null, null, null, null, 4,
                CandidateStatus.NEW, List.of("java"), 0, now, now);
    }
}
