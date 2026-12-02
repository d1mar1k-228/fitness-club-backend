package com.fitnessclub.fitnessclubbackend.service;

import com.fitnessclub.fitnessclubbackend.model.membership.Booking;
import com.fitnessclub.fitnessclubbackend.model.membership.BookingStatus;
import com.fitnessclub.fitnessclubbackend.model.membership.GroupSession;

import java.time.LocalDateTime;
import java.util.List;

public interface BookingService {
    // Базовые операции
    List<Booking> getAllBookings();
    Booking getBookingById(Long id);

    // Запись на занятие: проверяет все правила и списывает посещение с абонемента
    Booking bookSession(String clientEmail, Long sessionId);
    List<Booking> getMyBookings(String clientEmail); // Все записи вошедшего клиента (по его email)

    // Отмена записи: клиент отменяет свою, сотрудники (ADMIN, MANAGER) - любую. Посещение возвращается в абонемент
    void cancelBooking(Long bookingId, String requesterEmail, boolean isStaff);
    // Все записи на занятие: сотрудники видят любое занятие, тренер - только своё
    List<Booking> getBookingsForSession(Long sessionId, String requesterEmail, boolean isStaff);
    // Отметка посещаемости тренером своего занятия: ATTENDED (пришёл) или MISSED (не пришёл)
    Booking markAttendance(Long sessionId, Long clientId, BookingStatus status, String trainerEmail);
    // Отмена всех активных записей занятия, которое отменяется (вызывается из GroupSessionService)
    void cancelActiveBookingsOfSession(GroupSession session);

    List<Booking> getBookingsByClient(Long clientId);
    List<Booking> getBookingsBySession(Long sessionId);
    List<Booking> getBookingsByClientAndStatus(Long clientId, BookingStatus status);
    boolean isClientBookedForSession(Long clientId, Long sessionId);
    List<Booking> getActiveBookingsForSession(Long sessionId);
    List<Booking> getClientBookingsOverlapping(Long clientId, LocalDateTime start, LocalDateTime end); // Активные записи клиента, пересекающиеся с интервалом
}