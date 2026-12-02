package com.fitnessclub.fitnessclubbackend.model.membership;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fitnessclub.fitnessclubbackend.model.user.CustomerUser;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerSpecialization;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Занятие и запись ссылаются друг на друга.
 * Проверяем, что это не приводит к бесконечной рекурсии ни в JSON, ни в equals/hashCode.
 */
class GroupSessionSerializationTest {

    private GroupSession session;
    private Booking booking;
    private ObjectMapper mapper;

    @BeforeEach
    void setUp() {
        TrainerUser trainer = new TrainerUser(1L, "Сергей", "Тренеров", "trainer@fitness.ru", "pass", TrainerSpecialization.YOGA);
        CustomerUser client = new CustomerUser(2L, "Анна", "Клиентова", "client@fitness.ru", "pass");

        session = new GroupSession();
        session.setId(10L);
        session.setTrainer(trainer);
        session.setSessionType(TrainerSpecialization.YOGA);
        session.setStartTime(LocalDateTime.of(2030, 1, 1, 10, 0));
        session.setEndTime(LocalDateTime.of(2030, 1, 1, 11, 0));
        session.setMaxParticipants(10);

        booking = new Booking();
        booking.setId(20L);
        booking.setClient(client);
        booking.setSession(session);
        session.getBookings().add(booking);

        mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    }

    @Test
    void sessionWithBookings_isSerializedWithoutBookingsList() throws Exception {
        String json = mapper.writeValueAsString(session);

        assertTrue(json.contains("\"maxParticipants\":10"));
        assertFalse(json.contains("bookings"), "Список записей не должен попадать в JSON занятия");
    }

    @Test
    void booking_isSerializedWithSessionButWithoutMembership() throws Exception {
        String json = mapper.writeValueAsString(booking);

        assertTrue(json.contains("\"status\":\"BOOKED\""));
        assertTrue(json.contains("\"maxParticipants\":10"));
        assertFalse(json.contains("membership"), "Абонемент не должен попадать в JSON записи");
    }

    @Test
    void sessionAndBooking_hashCodeDoesNotOverflowStack() {
        assertDoesNotThrow(() -> session.hashCode());
        assertDoesNotThrow(() -> booking.hashCode());
    }
}