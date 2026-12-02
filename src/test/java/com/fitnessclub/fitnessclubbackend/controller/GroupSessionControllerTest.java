package com.fitnessclub.fitnessclubbackend.controller;

import com.fitnessclub.fitnessclubbackend.exception.BadRequestException;
import com.fitnessclub.fitnessclubbackend.exception.ResourceNotFoundException;
import com.fitnessclub.fitnessclubbackend.exception.ScheduleConflictException;
import com.fitnessclub.fitnessclubbackend.model.membership.GroupSession;
import com.fitnessclub.fitnessclubbackend.model.membership.GroupSessionRequest;
import com.fitnessclub.fitnessclubbackend.model.membership.SessionStatus;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerSpecialization;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerUser;
import com.fitnessclub.fitnessclubbackend.service.GroupSessionService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Проверяем контроллер занятий: права по ролям, проверку входных данных и передачу параметров в сервис.
 * Сервис подменён моком, поэтому бизнес-правила здесь не проверяются (они проверены в GroupSessionServiceTest).
 */
@SpringBootTest
@AutoConfigureMockMvc
class GroupSessionControllerTest {

    private static final String VALID_BODY = "{\"trainerId\":5,\"sessionType\":\"CROSSFIT\","
            + "\"startTime\":\"2099-01-01T10:00:00\",\"endTime\":\"2099-01-01T11:00:00\",\"maxParticipants\":10}";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private GroupSessionService groupSessionService;

    private GroupSession sampleSession() {
        GroupSession session = new GroupSession();
        session.setId(1L);
        session.setTrainer(new TrainerUser(5L, "Сергей", "Тренеров", "trainer@fitness.ru", "pass", TrainerSpecialization.CROSSFIT));
        session.setSessionType(TrainerSpecialization.CROSSFIT);
        session.setStartTime(LocalDateTime.of(2099, 1, 1, 10, 0));
        session.setEndTime(LocalDateTime.of(2099, 1, 1, 11, 0));
        session.setMaxParticipants(10);
        return session;
    }

    private ResultActions postValidSession() throws Exception {
        return mockMvc.perform(post("/api/sessions").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY));
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void testGetSessions_CustomerSeesScheduleWithDefaultFilters() throws Exception {
        mockMvc.perform(get("/api/sessions"))
                .andExpect(status().isOk());

        verify(groupSessionService).searchSessions(null, null, null, false, null);
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void testGetSessions_FiltersArePassedToService() throws Exception {
        mockMvc.perform(get("/api/sessions")
                        .param("trainerId", "4")
                        .param("type", "YOGA")
                        .param("date", "2030-01-31")
                        .param("onlyAvailable", "true")
                        .param("status", "CANCELLED"))
                .andExpect(status().isOk());

        verify(groupSessionService).searchSessions(
                4L, TrainerSpecialization.YOGA, LocalDate.of(2030, 1, 31), true, SessionStatus.CANCELLED);
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void testGetSessions_InvalidFilterValue_Returns400() throws Exception {
        mockMvc.perform(get("/api/sessions").param("type", "DANCING"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/sessions").param("date", "31-01-2030"))
                .andExpect(status().isBadRequest());

        verify(groupSessionService, never()).searchSessions(any(), any(), any(), anyBoolean(), any());
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void testGetSessionById_Found() throws Exception {
        when(groupSessionService.getSessionById(1L)).thenReturn(sampleSession());

        mockMvc.perform(get("/api/sessions/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.maxParticipants").value(10));
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void testGetSessionById_NotFound_Returns404() throws Exception {
        when(groupSessionService.getSessionById(99L)).thenThrow(new ResourceNotFoundException("Занятие с ID 99 не найдено"));

        mockMvc.perform(get("/api/sessions/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void testGetSessions_WithoutLogin_Returns401() throws Exception {
        mockMvc.perform(get("/api/sessions"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "trainer@fitness.ru", roles = "TRAINER")
    void testGetMySessions_TrainerGetsOwnSessionsByLogin() throws Exception {
        when(groupSessionService.getSessionsForTrainer("trainer@fitness.ru")).thenReturn(Arrays.asList(sampleSession()));

        // Заодно проверяем, что "my" не принимается за ID занятия
        mockMvc.perform(get("/api/sessions/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));

        verify(groupSessionService).getSessionsForTrainer("trainer@fitness.ru");
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void testGetMySessions_CustomerGets403() throws Exception {
        mockMvc.perform(get("/api/sessions/my"))
                .andExpect(status().isForbidden());

        verify(groupSessionService, never()).getSessionsForTrainer(any());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void testCreateSession_ManagerCreates_Returns201() throws Exception {
        when(groupSessionService.createSession(any(GroupSessionRequest.class))).thenReturn(sampleSession());

        postValidSession()
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));

        ArgumentCaptor<GroupSessionRequest> captor = ArgumentCaptor.forClass(GroupSessionRequest.class);
        verify(groupSessionService).createSession(captor.capture());
        assertEquals(5L, captor.getValue().getTrainerId());
        assertEquals(TrainerSpecialization.CROSSFIT, captor.getValue().getSessionType());
        assertEquals(LocalDateTime.of(2099, 1, 1, 10, 0), captor.getValue().getStartTime());
        assertEquals(10, captor.getValue().getMaxParticipants());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void testCreateSession_AdminCreates_Returns201() throws Exception {
        when(groupSessionService.createSession(any(GroupSessionRequest.class))).thenReturn(sampleSession());

        postValidSession().andExpect(status().isCreated());
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void testCreateSession_CustomerGets403() throws Exception {
        postValidSession().andExpect(status().isForbidden());

        verify(groupSessionService, never()).createSession(any());
    }

    @Test
    @WithMockUser(roles = "TRAINER")
    void testCreateSession_TrainerGets403() throws Exception {
        postValidSession().andExpect(status().isForbidden());

        verify(groupSessionService, never()).createSession(any());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void testCreateSession_EmptyBody_Returns400WithFieldNames() throws Exception {
        mockMvc.perform(post("/api/sessions").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("trainerId")))
                .andExpect(jsonPath("$.message").value(containsString("maxParticipants")));

        verify(groupSessionService, never()).createSession(any());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void testCreateSession_MaxParticipantsZero_Returns400() throws Exception {
        String body = VALID_BODY.replace("\"maxParticipants\":10", "\"maxParticipants\":0");

        mockMvc.perform(post("/api/sessions").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("maxParticipants")));
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void testCreateSession_TrainerIsBusy_Returns400() throws Exception {
        when(groupSessionService.createSession(any(GroupSessionRequest.class)))
                .thenThrow(new ScheduleConflictException("У тренера уже есть занятие в это время"));

        postValidSession()
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void testUpdateSession_ManagerUpdates_Returns200() throws Exception {
        when(groupSessionService.updateSession(eq(1L), any(GroupSessionRequest.class))).thenReturn(sampleSession());

        mockMvc.perform(put("/api/sessions/1").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void testUpdateSession_CustomerGets403() throws Exception {
        mockMvc.perform(put("/api/sessions/1").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isForbidden());

        verify(groupSessionService, never()).updateSession(any(), any());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void testCancelSession_ManagerCancels_Returns204() throws Exception {
        mockMvc.perform(delete("/api/sessions/1"))
                .andExpect(status().isNoContent());

        verify(groupSessionService).cancelSession(1L);
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void testCancelSession_CustomerGets403() throws Exception {
        mockMvc.perform(delete("/api/sessions/1"))
                .andExpect(status().isForbidden());

        verify(groupSessionService, never()).cancelSession(any());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void testCancelSession_AlreadyCancelled_Returns400() throws Exception {
        doThrow(new BadRequestException("Занятие с ID 1 уже отменено")).when(groupSessionService).cancelSession(1L);

        mockMvc.perform(delete("/api/sessions/1"))
                .andExpect(status().isBadRequest());
    }
}