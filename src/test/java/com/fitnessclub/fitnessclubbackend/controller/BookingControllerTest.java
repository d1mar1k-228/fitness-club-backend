package com.fitnessclub.fitnessclubbackend.controller;

import com.fitnessclub.fitnessclubbackend.exception.BadRequestException;
import com.fitnessclub.fitnessclubbackend.exception.ResourceNotFoundException;
import com.fitnessclub.fitnessclubbackend.exception.SessionFullException;
import com.fitnessclub.fitnessclubbackend.model.membership.Booking;
import com.fitnessclub.fitnessclubbackend.model.membership.BookingStatus;
import com.fitnessclub.fitnessclubbackend.model.membership.GroupSession;
import com.fitnessclub.fitnessclubbackend.model.user.CustomerUser;
import com.fitnessclub.fitnessclubbackend.service.BookingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Arrays;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Проверяем контроллер записей: права по ролям, проверку тела запроса и то, что клиент берётся из логина.
 * Сервис подменён моком, правила записи проверены в BookingServiceTest.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BookingControllerTest {

    private static final String BODY = "{\"sessionId\":10}";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BookingService bookingService;

    private Booking sampleBooking() {
        GroupSession session = new GroupSession();
        session.setId(10L);
        session.setStartTime(LocalDateTime.of(2099, 1, 10, 10, 0));
        session.setEndTime(LocalDateTime.of(2099, 1, 10, 11, 0));

        Booking booking = new Booking();
        booking.setId(1L);
        booking.setClient(new CustomerUser(3L, "Анна", "Клиентова", "client@fitness.ru", "pass"));
        booking.setSession(session);
        booking.setStatus(BookingStatus.BOOKED);
        return booking;
    }

    // ---------- Запись ----------

    @Test
    @WithMockUser(username = "client@fitness.ru", roles = "CUSTOMER")
    void testBookSession_ClientIsTakenFromLogin_Returns201() throws Exception {
        when(bookingService.bookSession("client@fitness.ru", 10L)).thenReturn(sampleBooking());

        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("BOOKED"));

        // Логин берётся из авторизации, ID занятия из тела запроса
        verify(bookingService).bookSession("client@fitness.ru", 10L);
    }

    @Test
    void testBookSession_OnlyCustomerCanBook() throws Exception {
        for (String role : Arrays.asList("ADMIN", "MANAGER", "TRAINER")) {
            mockMvc.perform(post("/api/bookings")
                            .with(user("someone@fitness.ru").roles(role))
                            .contentType(MediaType.APPLICATION_JSON).content(BODY))
                    .andExpect(status().isForbidden());
        }

        verify(bookingService, never()).bookSession(any(), anyLong());
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void testBookSession_EmptyBody_Returns400() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("sessionId")));

        verify(bookingService, never()).bookSession(any(), anyLong());
    }

    @Test
    @WithMockUser(username = "client@fitness.ru", roles = "CUSTOMER")
    void testBookSession_RuleErrorsAreConvertedToCodes() throws Exception {
        when(bookingService.bookSession("client@fitness.ru", 10L))
                .thenThrow(new SessionFullException("На занятии нет свободных мест"));
        when(bookingService.bookSession("client@fitness.ru", 99L))
                .thenThrow(new ResourceNotFoundException("Занятие с ID 99 не найдено"));

        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("{\"sessionId\":99}"))
                .andExpect(status().isNotFound());
    }

    // ---------- Мои записи ----------

    @Test
    @WithMockUser(username = "client@fitness.ru", roles = "CUSTOMER")
    void testGetMyBookings_ClientGetsOwnBookingsByLogin() throws Exception {
        when(bookingService.getMyBookings("client@fitness.ru")).thenReturn(Arrays.asList(sampleBooking()));

        mockMvc.perform(get("/api/bookings/my"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));

        verify(bookingService).getMyBookings("client@fitness.ru");
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void testGetMyBookings_NotACustomerGets403() throws Exception {
        mockMvc.perform(get("/api/bookings/my"))
                .andExpect(status().isForbidden());

        verify(bookingService, never()).getMyBookings(any());
    }

    @Test
    void testBookings_WithoutLogin_Returns401() throws Exception {
        mockMvc.perform(get("/api/bookings/my"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Отмена записи ----------

    @Test
    void testCancelBooking_ClientAndStaffCanCancel_StaffFlagIsPassed() throws Exception {
        // Клиент отменяет свою запись: сервис получает его логин и признак "не сотрудник"
        mockMvc.perform(delete("/api/bookings/1").with(user("client@fitness.ru").roles("CUSTOMER")))
                .andExpect(status().isNoContent());
        verify(bookingService).cancelBooking(1L, "client@fitness.ru", false);

        // Менеджер и админ - сотрудники, они могут отменять любые записи
        mockMvc.perform(delete("/api/bookings/2").with(user("manager@fitness.ru").roles("MANAGER")))
                .andExpect(status().isNoContent());
        verify(bookingService).cancelBooking(2L, "manager@fitness.ru", true);

        mockMvc.perform(delete("/api/bookings/3").with(user("admin@fitness.ru").roles("ADMIN")))
                .andExpect(status().isNoContent());
        verify(bookingService).cancelBooking(3L, "admin@fitness.ru", true);
    }

    @Test
    @WithMockUser(roles = "TRAINER")
    void testCancelBooking_TrainerGets403() throws Exception {
        mockMvc.perform(delete("/api/bookings/1"))
                .andExpect(status().isForbidden());

        verify(bookingService, never()).cancelBooking(anyLong(), any(), anyBoolean());
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void testCancelBooking_ServiceErrorsAreConvertedToCodes() throws Exception {
        doThrow(new AccessDeniedException("Клиент может отменить только свою запись"))
                .when(bookingService).cancelBooking(eq(1L), any(), anyBoolean());
        doThrow(new BadRequestException("Занятие уже началось"))
                .when(bookingService).cancelBooking(eq(2L), any(), anyBoolean());
        doThrow(new ResourceNotFoundException("Запись не найдена"))
                .when(bookingService).cancelBooking(eq(3L), any(), anyBoolean());

        mockMvc.perform(delete("/api/bookings/1")).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/bookings/2")).andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/bookings/3")).andExpect(status().isNotFound());
    }

    // ---------- Кто записан на занятие ----------

    @Test
    void testGetBookingsForSession_TrainerAndStaffAllowed_CustomerForbidden() throws Exception {
        when(bookingService.getBookingsForSession(eq(10L), any(), anyBoolean())).thenReturn(Arrays.asList(sampleBooking()));

        mockMvc.perform(get("/api/bookings/session/10").with(user("trainer@fitness.ru").roles("TRAINER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));
        verify(bookingService).getBookingsForSession(10L, "trainer@fitness.ru", false);   // тренер - не сотрудник

        mockMvc.perform(get("/api/bookings/session/10").with(user("manager@fitness.ru").roles("MANAGER")))
                .andExpect(status().isOk());
        verify(bookingService).getBookingsForSession(10L, "manager@fitness.ru", true);

        mockMvc.perform(get("/api/bookings/session/10").with(user("client@fitness.ru").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
    }
}