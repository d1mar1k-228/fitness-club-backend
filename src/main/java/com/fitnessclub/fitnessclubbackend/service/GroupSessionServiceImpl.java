package com.fitnessclub.fitnessclubbackend.service;

import com.fitnessclub.fitnessclubbackend.exception.BadRequestException;
import com.fitnessclub.fitnessclubbackend.exception.ResourceNotFoundException;
import com.fitnessclub.fitnessclubbackend.exception.ScheduleConflictException;
import com.fitnessclub.fitnessclubbackend.model.membership.GroupSession;
import com.fitnessclub.fitnessclubbackend.model.membership.GroupSessionRequest;
import com.fitnessclub.fitnessclubbackend.model.membership.SessionStatus;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerSpecialization;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerUser;
import com.fitnessclub.fitnessclubbackend.model.user.User;
import com.fitnessclub.fitnessclubbackend.repository.GroupSessionRepository;
import com.fitnessclub.fitnessclubbackend.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class GroupSessionServiceImpl implements GroupSessionService {

    private final GroupSessionRepository groupSessionRepository;
    private final UserRepository userRepository;
    private final BookingService bookingService;

    @Autowired
    public GroupSessionServiceImpl(GroupSessionRepository groupSessionRepository,
                                   UserRepository userRepository,
                                   BookingService bookingService) {
        this.groupSessionRepository = groupSessionRepository;
        this.userRepository = userRepository;
        this.bookingService = bookingService;
    }

    @Override
    public List<GroupSession> getAllSessions() {
        return groupSessionRepository.findAll();
    }

    @Override
    public GroupSession getSessionById(Long id) {
        return groupSessionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Занятие с ID " + id + " не найдено"));
    }

    @Override
    public GroupSession createSession(GroupSessionRequest request) {
        TrainerUser trainer = findTrainer(request.getTrainerId());
        checkTimeRange(request.getStartTime(), request.getEndTime());
        if (!request.getStartTime().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Нельзя создать занятие в прошлом. Укажите время начала в будущем");
        }
        checkTrainerIsFree(trainer.getId(), request.getStartTime(), request.getEndTime(), null);

        GroupSession session = new GroupSession();
        session.setTrainer(trainer);
        session.setSessionType(request.getSessionType());
        session.setStartTime(request.getStartTime());
        session.setEndTime(request.getEndTime());
        session.setMaxParticipants(request.getMaxParticipants());
        session.setCurrentParticipants(0);
        session.setStatus(SessionStatus.SCHEDULED);
        GroupSession saved = groupSessionRepository.save(session);
        log.info("Создано занятие ID {}: {}, тренер {}, {} - {}, мест: {}", saved.getId(), saved.getSessionType(),
                trainer.getEmail(), saved.getStartTime(), saved.getEndTime(), saved.getMaxParticipants());
        return saved;
    }

    @Override
    public GroupSession updateSession(Long id, GroupSessionRequest request) {
        GroupSession session = getSessionById(id);
        if (session.getStatus() != SessionStatus.SCHEDULED) {
            throw new BadRequestException("Изменить можно только запланированное занятие. Текущий статус: "
                    + session.getStatus().getDisplayName());
        }

        TrainerUser trainer = findTrainer(request.getTrainerId());
        checkTimeRange(request.getStartTime(), request.getEndTime());
        if (request.getMaxParticipants() < session.getCurrentParticipants()) {
            throw new BadRequestException("Нельзя уменьшить максимум участников до " + request.getMaxParticipants()
                    + ": на занятие уже записано " + session.getCurrentParticipants());
        }
        checkTrainerIsFree(trainer.getId(), request.getStartTime(), request.getEndTime(), id);

        session.setTrainer(trainer);
        session.setSessionType(request.getSessionType());
        session.setStartTime(request.getStartTime());
        session.setEndTime(request.getEndTime());
        session.setMaxParticipants(request.getMaxParticipants());
        GroupSession saved = groupSessionRepository.save(session);
        log.info("Изменено занятие ID {}", id);
        return saved;
    }

    /**
     * Отмена занятия: оно получает статус CANCELLED, а все активные записи на него отменяются
     * и клиентам возвращаются посещения. Всё в одной транзакции.
     */
    @Override
    @Transactional
    public void cancelSession(Long id) {
        // Блокируем занятие: пока оно отменяется, никто не успеет на него записаться
        GroupSession session = groupSessionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Занятие с ID " + id + " не найдено"));
        if (session.getStatus() == SessionStatus.CANCELLED) {
            throw new BadRequestException("Занятие с ID " + id + " уже отменено");
        }
        if (session.getStatus() == SessionStatus.COMPLETED) {
            throw new BadRequestException("Нельзя отменить уже завершённое занятие");
        }
        session.setStatus(SessionStatus.CANCELLED);
        bookingService.cancelActiveBookingsOfSession(session);
        groupSessionRepository.save(session);
        log.info("Отменено занятие ID {}", id);
    }

    // --- Расписание ---

    @Override
    public List<GroupSession> searchSessions(Long trainerId, TrainerSpecialization type, LocalDate date,
                                             boolean onlyAvailable, SessionStatus status) {
        SessionStatus effectiveStatus = (status != null) ? status : SessionStatus.SCHEDULED;
        LocalDateTime now = LocalDateTime.now();

        // Из базы берём занятия нужного статуса, остальные фильтры применяем здесь
        return groupSessionRepository.findByStatus(effectiveStatus).stream()
                // с датой показываем занятия этого дня, без даты - только предстоящие
                .filter(session -> (date != null)
                        ? session.getStartTime().toLocalDate().equals(date)
                        : !session.getStartTime().isBefore(now))
                .filter(session -> trainerId == null || session.getTrainer().getId().equals(trainerId))
                .filter(session -> type == null || session.getSessionType() == type)
                .filter(session -> !onlyAvailable || session.hasAvailableSpots())
                .sorted(Comparator.comparing(GroupSession::getStartTime))
                .collect(Collectors.toList());
    }

    @Override
    public List<GroupSession> getSessionsForTrainer(String trainerEmail) {
        User trainer = userRepository.findByEmail(trainerEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь с email '" + trainerEmail + "' не найден"));
        return groupSessionRepository.findByTrainerId(trainer.getId()).stream()
                .sorted(Comparator.comparing(GroupSession::getStartTime))
                .collect(Collectors.toList());
    }

    // --- Кастомные методы ---

    @Override
    public List<GroupSession> getSessionsByTrainer(Long trainerId) {
        return groupSessionRepository.findByTrainerId(trainerId);
    }

    @Override
    public List<GroupSession> getSessionsByStatus(SessionStatus status) {
        return groupSessionRepository.findByStatus(status);
    }

    @Override
    public List<GroupSession> getSessionsByType(TrainerSpecialization type) {
        return groupSessionRepository.findBySessionType(type);
    }

    @Override
    public List<GroupSession> getSessionsInTimeRange(SessionStatus status, LocalDateTime start, LocalDateTime end) {
        return groupSessionRepository.findByStatusAndStartTimeBetween(status, start, end);
    }

    @Override
    public List<GroupSession> getTrainerSessionsOverlapping(Long trainerId, LocalDateTime start, LocalDateTime end) {
        return groupSessionRepository.findOverlappingByTrainer(trainerId, SessionStatus.SCHEDULED, start, end);
    }

    @Override
    public List<GroupSession> getAvailableSessions() {
        return groupSessionRepository.findWithFreeSpots(SessionStatus.SCHEDULED);
    }

    // --- Проверки ---

    // Ищем тренера по ID: пользователь должен существовать и быть именно тренером
    private TrainerUser findTrainer(Long trainerId) {
        User user = userRepository.findById(trainerId)
                .orElseThrow(() -> new ResourceNotFoundException("Тренер с ID " + trainerId + " не найден"));
        if (user instanceof TrainerUser) {
            return (TrainerUser) user;
        }
        throw new BadRequestException("Пользователь с ID " + trainerId
                + " не является тренером. Укажите ID пользователя с ролью TRAINER");
    }

    private void checkTimeRange(LocalDateTime start, LocalDateTime end) {
        if (!end.isAfter(start)) {
            throw new BadRequestException("Время окончания должно быть позже времени начала");
        }
    }

    // ignoredSessionId - занятие, которое сейчас изменяем: само с собой оно пересекаться не может
    private void checkTrainerIsFree(Long trainerId, LocalDateTime start, LocalDateTime end, Long ignoredSessionId) {
        boolean busy = getTrainerSessionsOverlapping(trainerId, start, end).stream()
                .anyMatch(existing -> !existing.getId().equals(ignoredSessionId));
        if (busy) {
            throw new ScheduleConflictException("У тренера уже есть занятие в это время. "
                    + "Выберите другое время или другого тренера");
        }
    }
}