package com.fitnessclub.fitnessclubbackend.repository;

import com.fitnessclub.fitnessclubbackend.model.membership.Booking;
import com.fitnessclub.fitnessclubbackend.model.membership.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    /**
     * Найти все записи клиента
     */
    List<Booking> findByClientId(Long clientId);

    /**
     * Найти все записи на конкретное занятие
     */
    List<Booking> findBySessionId(Long sessionId);

    /**
     * Найти записи клиента по статусу
     */
    List<Booking> findByClientIdAndStatus(Long clientId, BookingStatus status);

    /**
     * Найти записи клиента с заданным статусом, занятия которых пересекаются с интервалом [start, end].
     * Два интервала пересекаются, если каждый из них начинается раньше, чем заканчивается другой.
     */
    @Query("select b from Booking b "
            + "where b.client.id = :clientId and b.status = :status "
            + "and b.session.startTime < :end and b.session.endTime > :start")
    List<Booking> findOverlappingByClient(@Param("clientId") Long clientId,
                                          @Param("status") BookingStatus status,
                                          @Param("start") LocalDateTime start,
                                          @Param("end") LocalDateTime end);

    /**
     * Проверить, есть ли у клиента запись на конкретное занятие с указанным статусом
     */
    boolean existsByClientIdAndSessionIdAndStatus(Long clientId, Long sessionId, BookingStatus status);

    /**
     * Найти все записи на занятие с указанным статусом
     */
    List<Booking> findBySessionIdAndStatus(Long sessionId, BookingStatus status);

    /**
     * Найти запись клиента на конкретное занятие с указанным статусом
     */
    Optional<Booking> findByClientIdAndSessionIdAndStatus(Long clientId, Long sessionId, BookingStatus status);

    /**
     * Найти ID занятия, на которое сделана запись. Само занятие при этом не загружается:
     */
    @Query("select b.session.id from Booking b where b.id = :bookingId")
    Optional<Long> findSessionIdByBookingId(@Param("bookingId") Long bookingId);
}