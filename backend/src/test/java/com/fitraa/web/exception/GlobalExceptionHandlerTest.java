package com.fitraa.web.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fitraa.domain.exception.BusinessRuleException;
import com.fitraa.domain.exception.ConflictException;
import com.fitraa.domain.exception.ForbiddenOperationException;
import com.fitraa.domain.exception.ResourceNotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new TestErrorController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldMapResourceNotFoundTo404ProblemDetail() throws Exception {
        mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/resource-not-found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Treino não encontrado"))
                .andExpect(jsonPath("$.instance").value("/test/not-found"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void shouldMapConflictTo409ProblemDetail() throws Exception {
        mockMvc.perform(get("/test/conflict"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/resource-conflict"))
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void shouldMapForbiddenOperationTo403ProblemDetail() throws Exception {
        mockMvc.perform(get("/test/forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/forbidden-operation"))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void shouldMapBusinessRuleTo422ProblemDetail() throws Exception {
        mockMvc.perform(get("/test/business-rule"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/invalid-split"))
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void shouldMapValidationErrorsTo400ProblemDetailWithFieldMap() throws Exception {
        mockMvc.perform(post("/test/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/validation-error"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.name").value("Nome é obrigatório"));
    }

    @Test
    void shouldHideInternalDetailsOnUnexpected500Error() throws Exception {
        mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("https://fitraa.app/errors/internal-server-error"))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.detail").value("Ocorreu um erro inesperado ao processar a solicitação."));
    }

    record SamplePayload(@NotBlank(message = "Nome é obrigatório") String name) {
    }

    @RestController
    static class TestErrorController {

        @GetMapping("/test/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Treino não encontrado");
        }

        @GetMapping("/test/conflict")
        void conflict() {
            throw new ConflictException("E-mail já cadastrado");
        }

        @GetMapping("/test/forbidden")
        void forbidden() {
            throw new ForbiddenOperationException("Recurso pertence a outro usuário");
        }

        @GetMapping("/test/business-rule")
        void businessRule() {
            throw new BusinessRuleException("invalid-split", "Divisão inválida");
        }

        @PostMapping("/test/validate")
        void validate(@Valid @RequestBody SamplePayload payload) {
            // Validation exercised before method body
        }

        @GetMapping("/test/unexpected")
        void unexpected() {
            throw new IllegalStateException("Internal secret database detail that must not leak");
        }
    }
}
