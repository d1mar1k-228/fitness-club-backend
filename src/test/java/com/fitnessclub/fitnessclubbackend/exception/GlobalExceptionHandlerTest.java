package com.fitnessclub.fitnessclubbackend.exception;

import com.fitnessclub.fitnessclubbackend.repository.MembershipRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Проверяем, что ошибки запросов превращаются в понятные коды ответа (400, 401, 403, 404, 405), а не в 500.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    // Репозиторий подменяем моком, чтобы тесты не обращались к базе данных
    @MockBean
    private MembershipRepository membershipRepository;

    @Test
    @WithMockUser(roles = "ADMIN")
    void testBrokenJson_Returns400() throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{broken"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void testUnknownEnumValue_Returns400() throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"SUPERUSER\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void testMissingRequiredParameter_Returns400() throws Exception {
        mockMvc.perform(get("/api/memberships/filter"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void testWrongTypeInPath_Returns400() throws Exception {
        mockMvc.perform(get("/api/memberships/abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void testUnknownUrl_Returns404() throws Exception {
        mockMvc.perform(get("/api/nothing/here"))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void testWrongHttpMethod_Returns405() throws Exception {
        mockMvc.perform(put("/api/users"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void testMembershipNotFound_Returns404() throws Exception {
        // Мок репозитория по умолчанию возвращает пустой Optional -> сервис кидает ResourceNotFoundException
        mockMvc.perform(get("/api/memberships/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void testCustomerCannotDeleteUser_Returns403() throws Exception {
        mockMvc.perform(delete("/api/users/5"))
                .andExpect(status().isForbidden());
    }

    @Test
    void testWithoutLogin_Returns401() throws Exception {
        mockMvc.perform(get("/api/memberships"))
                .andExpect(status().isUnauthorized());
    }
}