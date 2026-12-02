package com.fitnessclub.fitnessclubbackend.service;

import com.fitnessclub.fitnessclubbackend.model.membership.GroupSession;
import com.fitnessclub.fitnessclubbackend.model.membership.GroupSessionRequest;
import com.fitnessclub.fitnessclubbackend.model.membership.SessionStatus;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerSpecialization;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface GroupSessionService {
    // Базовые операции
    List<GroupSession> getAllSessions();
    GroupSession getSessionById(Long id);
    GroupSession createSession(GroupSessionRequest request);
    GroupSession updateSession(Long id, GroupSessionRequest request);
    void cancelSession(Long id); // Отмена: статус CANCELLED, физически занятие не удаляется

    // Расписание (все фильтры необязательные)
    List<GroupSession> searchSessions(Long trainerId, TrainerSpecialization type, LocalDate date,
                                      boolean onlyAvailable, SessionStatus status);
    List<GroupSession> getSessionsForTrainer(String trainerEmail); // Все занятия тренера по его email (логину)

    List<GroupSession> getSessionsByTrainer(Long trainerId);
    List<GroupSession> getSessionsByStatus(SessionStatus status);
    List<GroupSession> getSessionsByType(TrainerSpecialization type);
    List<GroupSession> getSessionsInTimeRange(SessionStatus status, LocalDateTime start, LocalDateTime end);
    List<GroupSession> getTrainerSessionsOverlapping(Long trainerId, LocalDateTime start, LocalDateTime end); // Запланированные занятия тренера, пересекающиеся с интервалом
    List<GroupSession> getAvailableSessions(); // Занятия, где есть свободные места
}