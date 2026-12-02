package com.fitnessclub.fitnessclubbackend.service;

import com.fitnessclub.fitnessclubbackend.exception.BadRequestException;
import com.fitnessclub.fitnessclubbackend.exception.ResourceNotFoundException;
import com.fitnessclub.fitnessclubbackend.exception.ScheduleConflictException;
import com.fitnessclub.fitnessclubbackend.model.membership.GroupSession;
import com.fitnessclub.fitnessclubbackend.model.membership.GroupSessionRequest;
import com.fitnessclub.fitnessclubbackend.model.membership.SessionStatus;
import com.fitnessclub.fitnessclubbackend.model.user.CustomerUser;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerSpecialization;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerUser;
import com.fitnessclub.fitnessclubbackend.repository.GroupSessionRepository;
import com.fitnessclub.fitnessclubbackend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest
class GroupSessionServiceTest {

    @Autowired
    private GroupSessionService groupSessionService;

    // Репозитории подменяем моками, чтобы тесты не обращались к базе данных
    @MockBean
    private GroupSessionRepository groupSessionRepository;

    @MockBean
    private UserRepository userRepository;

    // Отмену записей при отмене занятия проверяем в BookingServiceTest, здесь важно только, что она вызывается
    @MockBean
    private BookingService bookingService;

    private TrainerUser trainer;
    private GroupSessionRequest request;

    @BeforeEach
    void setUp() {
        trainer = new TrainerUser(5L, "Сергей", "Тренеров", "trainer@fitness.ru", "pass", TrainerSpecialization.CROSSFIT);

        // Корректный запрос на создание занятия в далёком будущем
        request = new GroupSessionRequest();
        request.setTrainerId(5L);
        request.setSessionType(TrainerSpecialization.CROSSFIT);
        request.setStartTime(LocalDateTime.of(2099, 1, 1, 10, 0));
        request.setEndTime(LocalDateTime.of(2099, 1, 1, 11, 0));
        request.setMaxParticipants(10);

        // По умолчанию: тренер найден, пересечений нет, save возвращает то, что ему передали
        when(userRepository.findById(5L)).thenReturn(Optional.of(trainer));
        when(groupSessionRepository.findOverlappingByTrainer(
                eq(5L), eq(SessionStatus.SCHEDULED), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(Collections.emptyList());
        when(groupSessionRepository.save(any(GroupSession.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    // Вспомогательный метод: занятие тренера с заданным ID, началом и числом записанных
    private GroupSession session(Long id, LocalDateTime start, int current, int max) {
        GroupSession session = new GroupSession();
        session.setId(id);
        session.setTrainer(trainer);
        session.setSessionType(TrainerSpecialization.CROSSFIT);
        session.setStartTime(start);
        session.setEndTime(start.plusHours(1));
        session.setMaxParticipants(max);
        session.setCurrentParticipants(current);
        return session;
    }

    private List<Long> ids(List<GroupSession> sessions) {
        return sessions.stream().map(GroupSession::getId).collect(Collectors.toList());
    }

    // ---------- Создание ----------

    @Test
    void testCreateSession_Success() {
        GroupSession created = groupSessionService.createSession(request);

        assertSame(trainer, created.getTrainer());
        assertEquals(SessionStatus.SCHEDULED, created.getStatus());
        assertEquals(0, created.getCurrentParticipants());
        assertEquals(10, created.getMaxParticipants());
        verify(groupSessionRepository).save(any(GroupSession.class));
    }

    @Test
    void testCreateSession_TrainerNotFound() {
        request.setTrainerId(99L);
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> groupSessionService.createSession(request));
        verify(groupSessionRepository, never()).save(any(GroupSession.class));
    }

    @Test
    void testCreateSession_UserIsNotTrainer() {
        request.setTrainerId(3L);
        when(userRepository.findById(3L))
                .thenReturn(Optional.of(new CustomerUser(3L, "Анна", "Клиентова", "client@fitness.ru", "pass")));

        assertThrows(BadRequestException.class, () -> groupSessionService.createSession(request));
        verify(groupSessionRepository, never()).save(any(GroupSession.class));
    }

    @Test
    void testCreateSession_EndNotAfterStart() {
        request.setEndTime(request.getStartTime());

        assertThrows(BadRequestException.class, () -> groupSessionService.createSession(request));
    }

    @Test
    void testCreateSession_StartInPast() {
        request.setStartTime(LocalDateTime.of(2020, 1, 1, 10, 0));
        request.setEndTime(LocalDateTime.of(2020, 1, 1, 11, 0));

        assertThrows(BadRequestException.class, () -> groupSessionService.createSession(request));
    }

    @Test
    void testCreateSession_TrainerIsBusy() {
        GroupSession existing = session(1L, LocalDateTime.of(2099, 1, 1, 10, 30), 0, 10);
        when(groupSessionRepository.findOverlappingByTrainer(
                eq(5L), eq(SessionStatus.SCHEDULED), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(Arrays.asList(existing));

        assertThrows(ScheduleConflictException.class, () -> groupSessionService.createSession(request));
        verify(groupSessionRepository, never()).save(any(GroupSession.class));
    }

    // ---------- Изменение ----------

    @Test
    void testUpdateSession_Success() {
        GroupSession existing = session(1L, request.getStartTime(), 3, 10);
        when(groupSessionRepository.findById(1L)).thenReturn(Optional.of(existing));
        request.setMaxParticipants(20);

        GroupSession updated = groupSessionService.updateSession(1L, request);

        assertEquals(20, updated.getMaxParticipants());
        verify(groupSessionRepository).save(existing);
    }

    @Test
    void testUpdateSession_MaxLessThanAlreadyBooked() {
        when(groupSessionRepository.findById(1L)).thenReturn(Optional.of(session(1L, request.getStartTime(), 8, 10)));
        request.setMaxParticipants(5);

        assertThrows(BadRequestException.class, () -> groupSessionService.updateSession(1L, request));
        verify(groupSessionRepository, never()).save(any(GroupSession.class));
    }

    @Test
    void testUpdateSession_CancelledSessionCannotBeChanged() {
        GroupSession cancelled = session(1L, request.getStartTime(), 0, 10);
        cancelled.setStatus(SessionStatus.CANCELLED);
        when(groupSessionRepository.findById(1L)).thenReturn(Optional.of(cancelled));

        assertThrows(BadRequestException.class, () -> groupSessionService.updateSession(1L, request));
        verify(groupSessionRepository, never()).save(any(GroupSession.class));
    }

    @Test
    void testUpdateSession_OverlapWithItselfIsNotAConflict() {
        GroupSession existing = session(1L, request.getStartTime(), 0, 10);
        when(groupSessionRepository.findById(1L)).thenReturn(Optional.of(existing));
        // Единственное "пересечение" - это само изменяемое занятие
        when(groupSessionRepository.findOverlappingByTrainer(
                eq(5L), eq(SessionStatus.SCHEDULED), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(Arrays.asList(existing));

        assertDoesNotThrow(() -> groupSessionService.updateSession(1L, request));
    }

    // ---------- Отмена ----------

    @Test
    void testCancelSession_Success_AlsoCancelsActiveBookings() {
        GroupSession existing = session(1L, request.getStartTime(), 2, 10);
        when(groupSessionRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(existing));

        groupSessionService.cancelSession(1L);

        assertEquals(SessionStatus.CANCELLED, existing.getStatus());
        // Записи на отменённое занятие отменяются, посещения возвращаются
        verify(bookingService).cancelActiveBookingsOfSession(existing);
        verify(groupSessionRepository).save(existing);
        // Физически занятие не удаляется, чтобы сохранилась история
        verify(groupSessionRepository, never()).delete(any(GroupSession.class));
    }

    @Test
    void testCancelSession_AlreadyCancelled() {
        GroupSession cancelled = session(1L, request.getStartTime(), 0, 10);
        cancelled.setStatus(SessionStatus.CANCELLED);
        when(groupSessionRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(cancelled));

        assertThrows(BadRequestException.class, () -> groupSessionService.cancelSession(1L));
        verify(bookingService, never()).cancelActiveBookingsOfSession(any(GroupSession.class));
    }

    @Test
    void testCancelSession_NotFound() {
        when(groupSessionRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> groupSessionService.cancelSession(99L));
        verify(bookingService, never()).cancelActiveBookingsOfSession(any(GroupSession.class));
    }

    @Test
    void testGetSessionById_NotFound() {
        when(groupSessionRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> groupSessionService.getSessionById(99L));
    }

    // ---------- Расписание и фильтры ----------

    @Test
    void testSearchSessions_ByDefaultShowsOnlyUpcomingScheduledSortedByStart() {
        GroupSession past = session(1L, LocalDateTime.of(2020, 1, 1, 10, 0), 0, 10);
        GroupSession later = session(2L, LocalDateTime.of(2099, 2, 1, 10, 0), 0, 10);
        GroupSession sooner = session(3L, LocalDateTime.of(2099, 1, 1, 10, 0), 0, 10);
        when(groupSessionRepository.findByStatus(SessionStatus.SCHEDULED)).thenReturn(Arrays.asList(past, later, sooner));

        List<GroupSession> result = groupSessionService.searchSessions(null, null, null, false, null);

        assertEquals(Arrays.asList(3L, 2L), ids(result));
    }

    @Test
    void testSearchSessions_ByDateShowsOnlyThatDay() {
        GroupSession firstDay = session(1L, LocalDateTime.of(2099, 1, 1, 10, 0), 0, 10);
        GroupSession secondDay = session(2L, LocalDateTime.of(2099, 1, 2, 10, 0), 0, 10);
        when(groupSessionRepository.findByStatus(SessionStatus.SCHEDULED)).thenReturn(Arrays.asList(firstDay, secondDay));

        List<GroupSession> result = groupSessionService.searchSessions(null, null, LocalDate.of(2099, 1, 2), false, null);

        assertEquals(Arrays.asList(2L), ids(result));
    }

    @Test
    void testSearchSessions_ByTrainerAndType() {
        TrainerUser otherTrainer = new TrainerUser(6L, "Олег", "Другой", "other@fitness.ru", "pass", TrainerSpecialization.YOGA);
        GroupSession mine = session(1L, LocalDateTime.of(2099, 1, 1, 10, 0), 0, 10);
        GroupSession others = session(2L, LocalDateTime.of(2099, 1, 1, 12, 0), 0, 10);
        others.setTrainer(otherTrainer);
        others.setSessionType(TrainerSpecialization.YOGA);
        when(groupSessionRepository.findByStatus(SessionStatus.SCHEDULED)).thenReturn(Arrays.asList(mine, others));

        assertEquals(Arrays.asList(2L), ids(groupSessionService.searchSessions(6L, null, null, false, null)));
        assertEquals(Arrays.asList(1L), ids(groupSessionService.searchSessions(null, TrainerSpecialization.CROSSFIT, null, false, null)));
    }

    @Test
    void testSearchSessions_OnlyAvailableHidesFullSessions() {
        GroupSession withSpots = session(1L, LocalDateTime.of(2099, 1, 1, 10, 0), 3, 10);
        GroupSession full = session(2L, LocalDateTime.of(2099, 1, 1, 12, 0), 10, 10);
        when(groupSessionRepository.findByStatus(SessionStatus.SCHEDULED)).thenReturn(Arrays.asList(withSpots, full));

        List<GroupSession> result = groupSessionService.searchSessions(null, null, null, true, null);

        assertEquals(Arrays.asList(1L), ids(result));
    }

    @Test
    void testGetSessionsForTrainer_ReturnsOwnSessionsSortedByStart() {
        when(userRepository.findByEmail("trainer@fitness.ru")).thenReturn(Optional.of(trainer));
        GroupSession later = session(1L, LocalDateTime.of(2099, 2, 1, 10, 0), 0, 10);
        GroupSession sooner = session(2L, LocalDateTime.of(2099, 1, 1, 10, 0), 0, 10);
        when(groupSessionRepository.findByTrainerId(5L)).thenReturn(Arrays.asList(later, sooner));

        List<GroupSession> result = groupSessionService.getSessionsForTrainer("trainer@fitness.ru");

        assertEquals(Arrays.asList(2L, 1L), ids(result));
    }

    // ---------- Запросы к репозиторию (из шага 0.2) ----------

    @Test
    void testGetAvailableSessions_UsesFreeSpotsQuery() {
        GroupSession withSpots = new GroupSession();
        withSpots.setMaxParticipants(10);
        withSpots.setCurrentParticipants(3);
        when(groupSessionRepository.findWithFreeSpots(SessionStatus.SCHEDULED)).thenReturn(Arrays.asList(withSpots));

        List<GroupSession> result = groupSessionService.getAvailableSessions();

        assertEquals(1, result.size());
        assertTrue(result.get(0).hasAvailableSpots());
        verify(groupSessionRepository).findWithFreeSpots(SessionStatus.SCHEDULED);
    }

    @Test
    void testGetTrainerSessionsOverlapping_LooksOnlyAtScheduledSessions() {
        LocalDateTime start = LocalDateTime.of(2030, 1, 1, 10, 0);
        LocalDateTime end = LocalDateTime.of(2030, 1, 1, 11, 0);
        when(groupSessionRepository.findOverlappingByTrainer(5L, SessionStatus.SCHEDULED, start, end))
                .thenReturn(Arrays.asList(new GroupSession()));

        List<GroupSession> result = groupSessionService.getTrainerSessionsOverlapping(5L, start, end);

        assertEquals(1, result.size());
        verify(groupSessionRepository).findOverlappingByTrainer(5L, SessionStatus.SCHEDULED, start, end);
    }
}