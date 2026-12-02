package com.fitnessclub.fitnessclubbackend.controller;

import com.fitnessclub.fitnessclubbackend.exception.BadRequestException;
import com.fitnessclub.fitnessclubbackend.exception.ResourceNotFoundException;
import com.fitnessclub.fitnessclubbackend.model.membership.Booking;
import com.fitnessclub.fitnessclubbackend.model.membership.BookingStatus;
import com.fitnessclub.fitnessclubbackend.service.BookingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Проверяем отметку посещаемости: права (только тренер), значение статуса по умолчанию и перевод ошибок в коды.
 * Правила отметки проверены в BookingServiceTest, сервис здесь подменён моком.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AttendanceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BookingService bookingService;

    @Test
    @WithMockUser(username = "trainer@fitness.ru", roles = "TRAINER")
    void testMarkAttendance_AttendedByDefault_MissedByParameter() throws Exception {
        Booking booking = new Booking();
        booking.setId(1L);
        booking.setStatus(BookingStatus.ATTENDED);
        when(bookingService.markAttendance(10L, 3L, BookingStatus.ATTENDED, "trainer@fitness.ru")).thenReturn(booking);

        // Без параметра отмечается "пришёл", тренер определяется по логину
        mockMvc.perform(post("/api/sessions/10/attendance/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ATTENDED"));
        verify(bookingService).markAttendance(10L, 3L, BookingStatus.ATTENDED, "trainer@fitness.ru");

        mockMvc.perform(post("/api/sessions/10/attendance/3").param("status", "MISSED"))
                .andExpect(status().isOk());
        verify(bookingService).markAttendance(10L, 3L, BookingStatus.MISSED, "trainer@fitness.ru");
    }

    @Test
    void testMarkAttendance_OnlyTrainerAllowed() throws Exception {
        for (String role : Arrays.asList("ADMIN", "MANAGER", "CUSTOMER")) {
            mockMvc.perform(post("/api/sessions/10/attendance/3").with(user("someone@fitness.ru").roles(role)))
                    .andExpect(status().isForbidden());
        }

        verify(bookingService, never()).markAttendance(anyLong(), anyLong(), any(), any());
    }

    @Test
    @WithMockUser(roles = "TRAINER")
    void testMarkAttendance_InvalidStatusValue_Returns400() throws Exception {
        mockMvc.perform(post("/api/sessions/10/attendance/3").param("status", "PRESENT"))
                .andExpect(status().isBadRequest());

        verify(bookingService, never()).markAttendance(anyLong(), anyLong(), any(), any());
    }

    @Test
    @WithMockUser(roles = "TRAINER")
    void testMarkAttendance_ServiceErrorsAreConvertedToCodes() throws Exception {
        when(bookingService.markAttendance(eq(1L), anyLong(), any(), any()))
                .thenThrow(new AccessDeniedException("Тренер может работать только со своими занятиями"));
        when(bookingService.markAttendance(eq(2L), anyLong(), any(), any()))
                .thenThrow(new BadRequestException("Отметить посещаемость можно только после начала занятия"));
        when(bookingService.markAttendance(eq(3L), anyLong(), any(), any()))
                .thenThrow(new ResourceNotFoundException("У клиента нет активной записи на это занятие"));

        mockMvc.perform(post("/api/sessions/1/attendance/3")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/sessions/2/attendance/3")).andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/sessions/3/attendance/3")).andExpect(status().isNotFound());
    }
}