package com.fitnessclub.fitnessclubbackend.repository;

import com.fitnessclub.fitnessclubbackend.model.membership.GroupSession;
import com.fitnessclub.fitnessclubbackend.model.membership.SessionStatus;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerSpecialization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface GroupSessionRepository extends JpaRepository<GroupSession, Long> {

    /**
     * Найти все занятия конкретного тренера
     */
    List<GroupSession> findByTrainerId(Long trainerId);

    /**
     * Найти все занятия по статусу
     */
    List<GroupSession> findByStatus(SessionStatus status);

    /**
     * Найти все занятия по типу (специализации)
     */
    List<GroupSession> findBySessionType(TrainerSpecialization sessionType);

    /**
     * Найти все занятия с заданным статусом, которые начинаются в заданном диапазоне времени
     */
    List<GroupSession> findByStatusAndStartTimeBetween(
            SessionStatus status, LocalDateTime start, LocalDateTime end);

    /**
     * Найти занятия тренера с заданным статусом, пересекающиеся с интервалом [start, end]
     * (чтобы тренер не вёл два занятия одновременно).
     * Два интервала пересекаются, если каждый из них начинается раньше, чем заканчивается другой.
     */
    @Query("select s from GroupSession s "
            + "where s.trainer.id = :trainerId and s.status = :status "
            + "and s.startTime < :end and s.endTime > :start")
    List<GroupSession> findOverlappingByTrainer(@Param("trainerId") Long trainerId,
                                                @Param("status") SessionStatus status,
                                                @Param("start") LocalDateTime start,
                                                @Param("end") LocalDateTime end);

    /**
     * Найти занятия с заданным статусом, на которые ещё остались свободные места
     */
    @Query("select s from GroupSession s "
            + "where s.status = :status and s.currentParticipants < s.maxParticipants")
    List<GroupSession> findWithFreeSpots(@Param("status") SessionStatus status);

    /**
     * Найти занятие по ID и заблокировать строку в базе до конца транзакции.
     * Нужно при записи на занятие: пока один клиент записывается, другой ждёт,
     * иначе двое одновременно займут последнее свободное место.
     * Работает только внутри транзакции (@Transactional).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from GroupSession s where s.id = :id")
    Optional<GroupSession> findByIdForUpdate(@Param("id") Long id);
}