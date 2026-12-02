package com.fitnessclub.fitnessclubbackend.service;

import com.fitnessclub.fitnessclubbackend.exception.BadRequestException;
import com.fitnessclub.fitnessclubbackend.exception.DuplicateBookingException;
import com.fitnessclub.fitnessclubbackend.exception.MembershipRequiredException;
import com.fitnessclub.fitnessclubbackend.exception.ResourceNotFoundException;
import com.fitnessclub.fitnessclubbackend.exception.ScheduleConflictException;
import com.fitnessclub.fitnessclubbackend.exception.SessionFullException;
import com.fitnessclub.fitnessclubbackend.model.membership.Booking;
import com.fitnessclub.fitnessclubbackend.model.membership.BookingStatus;
import com.fitnessclub.fitnessclubbackend.model.membership.GroupSession;
import com.fitnessclub.fitnessclubbackend.model.membership.Membership;
import com.fitnessclub.fitnessclubbackend.model.membership.MembershipAccess;
import com.fitnessclub.fitnessclubbackend.model.membership.MembershipDuration;
import com.fitnessclub.fitnessclubbackend.model.membership.SessionStatus;
import com.fitnessclub.fitnessclubbackend.model.user.CustomerUser;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerSpecialization;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerUser;
import com.fitnessclub.fitnessclubbackend.repository.BookingRepository;
import com.fitnessclub.fitnessclubbackend.repository.GroupSessionRepository;
import com.fitnessclub.fitnessclubbackend.repository.MembershipRepository;
import com.fitnessclub.fitnessclubbackend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.access.AccessDeniedException;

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
class BookingServiceTest {

    @Autowired
    private BookingService bookingService;

    // Репозитории подменяем моками, чтобы тесты не обращались к базе данных
    @MockBean
    private BookingRepository bookingRepository;

    @MockBean
    private GroupSessionRepository groupSessionRepository;

    @MockBean
    private MembershipRepository membershipRepository;

    @MockBean
    private UserRepository userRepository;

    private CustomerUser client;
    private GroupSession session;
    private Membership membership;

    @BeforeEach
    void setUp() {
        client = new CustomerUser(3L, "Анна", "Клиентова", "client@fitness.ru", "pass");

        TrainerUser trainer = new TrainerUser(5L, "Сергей", "Тренеров", "trainer@fitness.ru", "pass", TrainerSpecialization.CROSSFIT);
        session = new GroupSession();
        session.setId(10L);
        session.setTrainer(trainer);
        session.setSessionType(TrainerSpecialization.CROSSFIT);
        session.setStartTime(LocalDateTime.of(2099, 1, 10, 10, 0));
        session.setEndTime(LocalDateTime.of(2099, 1, 10, 11, 0));
        session.setMaxParticipants(10);
        session.setCurrentParticipants(3);

        membership = membership(1L, MembershipAccess.GROUP_8, 8, LocalDate.of(2099, 1, 31));

        // По умолчанию всё в порядке: занятие и клиент найдены, записи ещё нет, абонемент подходит, пересечений нет
        when(groupSessionRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(session));
        when(userRepository.findByEmail("client@fitness.ru")).thenReturn(Optional.of(client));
        when(bookingRepository.existsByClientIdAndSessionIdAndStatus(3L, 10L, BookingStatus.BOOKED)).thenReturn(false);
        when(membershipRepository.findByClientIdAndIsActiveTrueAndVisitsLeftGreaterThan(3L, 0))
                .thenReturn(Arrays.asList(membership));
        when(bookingRepository.findOverlappingByClient(
                eq(3L), eq(BookingStatus.BOOKED), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(Collections.emptyList());
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    // Вспомогательный метод: абонемент клиента, который действует с 1 декабря 2098 по endDate
    private Membership membership(Long id, MembershipAccess access, int visitsLeft, LocalDate endDate) {
        Membership result = new Membership();
        result.setId(id);
        result.setClient(client);
        result.setDuration(MembershipDuration.MONTHLY);
        result.setAccess(access);
        result.setVisitsLeft(visitsLeft);
        result.setActive(true);
        result.setStartDate(LocalDate.of(2098, 12, 1));
        result.setEndDate(endDate);
        return result;
    }

    private void assertNothingSaved() {
        verify(bookingRepository, never()).save(any(Booking.class));
        verify(membershipRepository, never()).save(any(Membership.class));
    }

    // Вспомогательный метод: запись клиента на занятие session с заданным статусом и абонементом
    private Booking booking(Long id, BookingStatus status, Membership linkedMembership) {
        Booking result = new Booking();
        result.setId(id);
        result.setClient(client);
        result.setSession(session);
        result.setMembership(linkedMembership);
        result.setStatus(status);
        return result;
    }

    // Репозитории "знают" эту запись: сначала находится ID занятия, потом сама запись
    private void givenExistingBooking(Booking booking) {
        when(bookingRepository.findSessionIdByBookingId(booking.getId())).thenReturn(Optional.of(10L));
        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));
    }

    // Занятие уже началось (для отметки посещаемости)
    private void givenSessionAlreadyStarted() {
        session.setStartTime(LocalDateTime.of(2020, 1, 10, 10, 0));
        session.setEndTime(LocalDateTime.of(2020, 1, 10, 11, 0));
        when(groupSessionRepository.findById(10L)).thenReturn(Optional.of(session));
    }

    // ---------- Запись на занятие ----------

    @Test
    void testBookSession_Success() {
        Booking booking = bookingService.bookSession("client@fitness.ru", 10L);

        assertSame(client, booking.getClient());
        assertSame(session, booking.getSession());
        assertEquals(BookingStatus.BOOKED, booking.getStatus());
        // Запись помнит, с какого абонемента списано посещение
        assertSame(membership, booking.getMembership());
        assertEquals(4, session.getCurrentParticipants());
        assertEquals(7, membership.getVisitsLeft());
        verify(groupSessionRepository).save(session);
        verify(membershipRepository).save(membership);
        verify(bookingRepository).save(any(Booking.class));
    }

    @Test
    void testBookSession_SessionNotFound() {
        when(groupSessionRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> bookingService.bookSession("client@fitness.ru", 99L));
        assertNothingSaved();
    }

    @Test
    void testBookSession_CancelledOrAlreadyStartedSession() {
        session.setStatus(SessionStatus.CANCELLED);
        BadRequestException cancelled = assertThrows(BadRequestException.class,
                () -> bookingService.bookSession("client@fitness.ru", 10L));
        // Именно общая ошибка 400, а не одно из специальных правил записи (иначе проверка могла бы пройти по ошибке)
        assertEquals(BadRequestException.class, cancelled.getClass());

        session.setStatus(SessionStatus.SCHEDULED);
        session.setStartTime(LocalDateTime.of(2020, 1, 10, 10, 0));
        session.setEndTime(LocalDateTime.of(2020, 1, 10, 11, 0));
        BadRequestException started = assertThrows(BadRequestException.class,
                () -> bookingService.bookSession("client@fitness.ru", 10L));
        assertEquals(BadRequestException.class, started.getClass());

        assertNothingSaved();
    }

    @Test
    void testBookSession_AlreadyBooked() {
        when(bookingRepository.existsByClientIdAndSessionIdAndStatus(3L, 10L, BookingStatus.BOOKED)).thenReturn(true);

        assertThrows(DuplicateBookingException.class, () -> bookingService.bookSession("client@fitness.ru", 10L));
        assertNothingSaved();
    }

    @Test
    void testBookSession_SessionIsFull() {
        session.setCurrentParticipants(10);

        assertThrows(SessionFullException.class, () -> bookingService.bookSession("client@fitness.ru", 10L));
        assertNothingSaved();
    }

    @Test
    void testBookSession_NoSuitableMembership() {
        // Абонементов нет совсем
        when(membershipRepository.findByClientIdAndIsActiveTrueAndVisitsLeftGreaterThan(3L, 0))
                .thenReturn(Collections.emptyList());
        assertThrows(MembershipRequiredException.class, () -> bookingService.bookSession("client@fitness.ru", 10L));

        // Есть только тренажёрный зал: на групповые занятия он не даёт доступа
        when(membershipRepository.findByClientIdAndIsActiveTrueAndVisitsLeftGreaterThan(3L, 0))
                .thenReturn(Arrays.asList(membership(2L, MembershipAccess.GYM_ONLY, 5, LocalDate.of(2099, 1, 31))));
        assertThrows(MembershipRequiredException.class, () -> bookingService.bookSession("client@fitness.ru", 10L));

        // Групповой абонемент закончится раньше, чем пройдёт занятие
        when(membershipRepository.findByClientIdAndIsActiveTrueAndVisitsLeftGreaterThan(3L, 0))
                .thenReturn(Arrays.asList(membership(3L, MembershipAccess.GROUP_8, 8, LocalDate.of(2099, 1, 5))));
        assertThrows(MembershipRequiredException.class, () -> bookingService.bookSession("client@fitness.ru", 10L));

        assertNothingSaved();
    }

    @Test
    void testBookSession_UsesMembershipThatExpiresFirst() {
        Membership expiresLater = membership(2L, MembershipAccess.GROUP_12, 12, LocalDate.of(2099, 3, 1));
        Membership expiresSooner = membership(3L, MembershipAccess.GROUP_4, 4, LocalDate.of(2099, 1, 20));
        when(membershipRepository.findByClientIdAndIsActiveTrueAndVisitsLeftGreaterThan(3L, 0))
                .thenReturn(Arrays.asList(expiresLater, expiresSooner));

        Booking booking = bookingService.bookSession("client@fitness.ru", 10L);

        assertSame(expiresSooner, booking.getMembership());
        assertEquals(3, expiresSooner.getVisitsLeft());
        assertEquals(12, expiresLater.getVisitsLeft());
    }

    @Test
    void testBookSession_ClientAlreadyHasAnotherSessionAtThisTime() {
        when(bookingRepository.findOverlappingByClient(
                eq(3L), eq(BookingStatus.BOOKED), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(Arrays.asList(new Booking()));

        assertThrows(ScheduleConflictException.class, () -> bookingService.bookSession("client@fitness.ru", 10L));
        assertNothingSaved();
    }

    // ---------- Мои записи ----------

    @Test
    void testGetMyBookings_SortedBySessionStart() {
        GroupSession later = new GroupSession();
        later.setStartTime(LocalDateTime.of(2099, 2, 1, 10, 0));
        Booking laterBooking = new Booking();
        laterBooking.setId(1L);
        laterBooking.setSession(later);
        Booking soonerBooking = new Booking();
        soonerBooking.setId(2L);
        soonerBooking.setSession(session);
        when(bookingRepository.findByClientId(3L)).thenReturn(Arrays.asList(laterBooking, soonerBooking));

        List<Booking> result = bookingService.getMyBookings("client@fitness.ru");

        assertEquals(Arrays.asList(2L, 1L), result.stream().map(Booking::getId).collect(Collectors.toList()));
    }

    // ---------- Отмена записи ----------

    @Test
    void testCancelBooking_ClientCancelsOwnBooking() {
        membership.setVisitsLeft(7);          // одно посещение уже списано при записи
        session.setCurrentParticipants(4);
        Booking booking = booking(1L, BookingStatus.BOOKED, membership);
        givenExistingBooking(booking);

        bookingService.cancelBooking(1L, "client@fitness.ru", false);

        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertEquals(8, membership.getVisitsLeft());          // посещение вернулось в абонемент
        assertEquals(3, session.getCurrentParticipants());    // место освободилось
        verify(bookingRepository).save(booking);
        verify(membershipRepository).save(membership);
        verify(groupSessionRepository).save(session);
    }

    @Test
    void testCancelBooking_SomeoneElsesBookingIsForbiddenForClientButAllowedForStaff() {
        Booking booking = booking(1L, BookingStatus.BOOKED, membership);
        givenExistingBooking(booking);

        assertThrows(AccessDeniedException.class, () -> bookingService.cancelBooking(1L, "other@fitness.ru", false));
        assertEquals(BookingStatus.BOOKED, booking.getStatus());
        verify(bookingRepository, never()).save(any(Booking.class));

        // Сотрудник (ADMIN или MANAGER) может отменить любую запись
        bookingService.cancelBooking(1L, "manager@fitness.ru", true);
        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
    }

    @Test
    void testCancelBooking_OnlyActiveBookingBeforeSessionStart() {
        Booking attended = booking(1L, BookingStatus.ATTENDED, membership);
        givenExistingBooking(attended);
        BadRequestException notActive = assertThrows(BadRequestException.class,
                () -> bookingService.cancelBooking(1L, "client@fitness.ru", false));
        assertEquals(BadRequestException.class, notActive.getClass());

        Booking active = booking(2L, BookingStatus.BOOKED, membership);
        givenExistingBooking(active);
        session.setStartTime(LocalDateTime.of(2020, 1, 10, 10, 0));
        BadRequestException started = assertThrows(BadRequestException.class,
                () -> bookingService.cancelBooking(2L, "client@fitness.ru", false));
        assertEquals(BadRequestException.class, started.getClass());

        assertNothingSaved();
    }

    @Test
    void testCancelBooking_OldBookingWithoutMembershipIsCancelledWithoutRefund() {
        Booking booking = booking(1L, BookingStatus.BOOKED, null);
        givenExistingBooking(booking);

        bookingService.cancelBooking(1L, "client@fitness.ru", false);

        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertEquals(2, session.getCurrentParticipants());
        verify(membershipRepository, never()).save(any(Membership.class));
    }

    @Test
    void testCancelActiveBookingsOfSession_CancelsAllAndRefundsVisits() {
        Membership other = membership(2L, MembershipAccess.GROUP_4, 3, LocalDate.of(2099, 1, 31));
        membership.setVisitsLeft(5);
        Booking first = booking(1L, BookingStatus.BOOKED, membership);
        Booking second = booking(2L, BookingStatus.BOOKED, other);
        when(bookingRepository.findBySessionIdAndStatus(10L, BookingStatus.BOOKED)).thenReturn(Arrays.asList(first, second));

        bookingService.cancelActiveBookingsOfSession(session);

        assertEquals(BookingStatus.CANCELLED, first.getStatus());
        assertEquals(BookingStatus.CANCELLED, second.getStatus());
        assertEquals(6, membership.getVisitsLeft());
        assertEquals(4, other.getVisitsLeft());
        assertEquals(0, session.getCurrentParticipants());
    }

    // ---------- Список записавшихся ----------

    @Test
    void testGetBookingsForSession_StaffSeesAnySession_TrainerOnlyOwn() {
        when(groupSessionRepository.findById(10L)).thenReturn(Optional.of(session));
        Booking later = booking(1L, BookingStatus.BOOKED, membership);
        later.setBookedAt(LocalDateTime.of(2099, 1, 2, 10, 0));
        Booking sooner = booking(2L, BookingStatus.CANCELLED, membership);
        sooner.setBookedAt(LocalDateTime.of(2099, 1, 1, 10, 0));
        when(bookingRepository.findBySessionId(10L)).thenReturn(Arrays.asList(later, sooner));

        // Сотрудник видит любое занятие, записи идут по времени записи
        List<Booking> forStaff = bookingService.getBookingsForSession(10L, "manager@fitness.ru", true);
        assertEquals(Arrays.asList(2L, 1L), forStaff.stream().map(Booking::getId).collect(Collectors.toList()));

        // Тренер видит своё занятие и не видит чужое
        assertEquals(2, bookingService.getBookingsForSession(10L, "trainer@fitness.ru", false).size());
        assertThrows(AccessDeniedException.class,
                () -> bookingService.getBookingsForSession(10L, "other-trainer@fitness.ru", false));
    }

    // ---------- Посещаемость ----------

    @Test
    void testMarkAttendance_TrainerMarksAttendedAndMissed_VisitIsNotReturned() {
        givenSessionAlreadyStarted();
        membership.setVisitsLeft(7);
        Booking attendedBooking = booking(1L, BookingStatus.BOOKED, membership);
        when(bookingRepository.findByClientIdAndSessionIdAndStatus(3L, 10L, BookingStatus.BOOKED))
                .thenReturn(Optional.of(attendedBooking));

        Booking attended = bookingService.markAttendance(10L, 3L, BookingStatus.ATTENDED, "trainer@fitness.ru");
        assertEquals(BookingStatus.ATTENDED, attended.getStatus());

        Booking missedBooking = booking(2L, BookingStatus.BOOKED, membership);
        when(bookingRepository.findByClientIdAndSessionIdAndStatus(3L, 10L, BookingStatus.BOOKED))
                .thenReturn(Optional.of(missedBooking));
        Booking missed = bookingService.markAttendance(10L, 3L, BookingStatus.MISSED, "trainer@fitness.ru");
        assertEquals(BookingStatus.MISSED, missed.getStatus());

        // Клиент записался и не пришёл: посещение остаётся списанным
        assertEquals(7, membership.getVisitsLeft());
    }

    @Test
    void testMarkAttendance_Rules() {
        givenSessionAlreadyStarted();
        Booking active = booking(1L, BookingStatus.BOOKED, membership);
        when(bookingRepository.findByClientIdAndSessionIdAndStatus(3L, 10L, BookingStatus.BOOKED))
                .thenReturn(Optional.of(active));

        // Отметить можно только ATTENDED или MISSED
        BadRequestException wrongStatus = assertThrows(BadRequestException.class,
                () -> bookingService.markAttendance(10L, 3L, BookingStatus.CANCELLED, "trainer@fitness.ru"));
        assertEquals(BadRequestException.class, wrongStatus.getClass());

        // Чужое занятие
        assertThrows(AccessDeniedException.class,
                () -> bookingService.markAttendance(10L, 3L, BookingStatus.ATTENDED, "other-trainer@fitness.ru"));

        // У клиента нет активной записи
        assertThrows(ResourceNotFoundException.class,
                () -> bookingService.markAttendance(10L, 99L, BookingStatus.ATTENDED, "trainer@fitness.ru"));

        // Занятие ещё не началось
        session.setStartTime(LocalDateTime.of(2099, 1, 10, 10, 0));
        BadRequestException notStarted = assertThrows(BadRequestException.class,
                () -> bookingService.markAttendance(10L, 3L, BookingStatus.ATTENDED, "trainer@fitness.ru"));
        assertEquals(BadRequestException.class, notStarted.getClass());

        assertEquals(BookingStatus.BOOKED, active.getStatus());
    }

    // ---------- Запросы к репозиторию (из шага 0.2) ----------

    @Test
    void testIsClientBookedForSession_OnlyActiveBookingCounts() {
        when(bookingRepository.existsByClientIdAndSessionIdAndStatus(1L, 2L, BookingStatus.BOOKED)).thenReturn(true);

        assertTrue(bookingService.isClientBookedForSession(1L, 2L));

        // Смотрим только на активные записи: отменённая запись не должна мешать записаться снова
        verify(bookingRepository).existsByClientIdAndSessionIdAndStatus(1L, 2L, BookingStatus.BOOKED);
        verify(bookingRepository, never()).existsByClientIdAndSessionIdAndStatus(1L, 2L, BookingStatus.CANCELLED);
    }

    @Test
    void testIsClientBookedForSession_NoActiveBooking() {
        assertFalse(bookingService.isClientBookedForSession(1L, 2L));
    }

    @Test
    void testGetClientBookingsOverlapping_LooksOnlyAtActiveBookings() {
        LocalDateTime start = LocalDateTime.of(2030, 1, 1, 10, 0);
        LocalDateTime end = LocalDateTime.of(2030, 1, 1, 11, 0);
        when(bookingRepository.findOverlappingByClient(1L, BookingStatus.BOOKED, start, end))
                .thenReturn(Arrays.asList(new Booking()));

        List<Booking> result = bookingService.getClientBookingsOverlapping(1L, start, end);

        assertEquals(1, result.size());
        verify(bookingRepository).findOverlappingByClient(1L, BookingStatus.BOOKED, start, end);
    }
}