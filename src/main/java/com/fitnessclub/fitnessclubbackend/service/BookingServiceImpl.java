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
import com.fitnessclub.fitnessclubbackend.model.membership.SessionStatus;
import com.fitnessclub.fitnessclubbackend.model.user.CustomerUser;
import com.fitnessclub.fitnessclubbackend.model.user.User;
import com.fitnessclub.fitnessclubbackend.repository.BookingRepository;
import com.fitnessclub.fitnessclubbackend.repository.GroupSessionRepository;
import com.fitnessclub.fitnessclubbackend.repository.MembershipRepository;
import com.fitnessclub.fitnessclubbackend.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class BookingServiceImpl implements BookingService {

    private final BookingRepository bookingRepository;
    private final GroupSessionRepository groupSessionRepository;
    private final MembershipRepository membershipRepository;
    private final UserRepository userRepository;

    @Autowired
    public BookingServiceImpl(BookingRepository bookingRepository,
                              GroupSessionRepository groupSessionRepository,
                              MembershipRepository membershipRepository,
                              UserRepository userRepository) {
        this.bookingRepository = bookingRepository;
        this.groupSessionRepository = groupSessionRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
    }

    @Override
    public List<Booking> getAllBookings() {
        return bookingRepository.findAll();
    }

    @Override
    public Booking getBookingById(Long id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Запись на занятие с ID " + id + " не найдена"));
    }

    /**
     * Запись клиента на занятие. Всё выполняется в одной транзакции:
     * либо запись создана и посещение списано, либо не изменилось ничего.
     */
    @Override
    @Transactional
    public Booking bookSession(String clientEmail, Long sessionId) {
        // 1. Занятие. Читаем с блокировкой строки: пока идёт запись, другой клиент ждёт,
        // поэтому двое не смогут занять последнее место одновременно
        GroupSession session = groupSessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Занятие с ID " + sessionId + " не найдено"));

        // 2. Занятие запланировано и ещё не началось
        if (session.getStatus() != SessionStatus.SCHEDULED) {
            throw new BadRequestException("На это занятие нельзя записаться. Статус занятия: "
                    + session.getStatus().getDisplayName());
        }
        if (!session.getStartTime().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Это занятие уже началось или прошло. Выберите одно из предстоящих занятий");
        }

        CustomerUser client = findClient(clientEmail);

        // 3. Клиент ещё не записан (отменённая запись не мешает записаться снова)
        if (isClientBookedForSession(client.getId(), sessionId)) {
            throw new DuplicateBookingException("Вы уже записаны на это занятие");
        }

        // 4. Есть свободные места
        if (!session.hasAvailableSpots()) {
            throw new SessionFullException("На занятии нет свободных мест (" + session.getCurrentParticipants()
                    + " из " + session.getMaxParticipants() + "). Выберите другое занятие");
        }

        // 5. Есть подходящий абонемент
        Membership membership = findSuitableMembership(client.getId(), session.getStartTime().toLocalDate());

        // 6. У клиента нет другого занятия в это время
        if (!getClientBookingsOverlapping(client.getId(), session.getStartTime(), session.getEndTime()).isEmpty()) {
            throw new ScheduleConflictException("У вас уже есть запись на другое занятие в это время. "
                    + "Выберите другое время");
        }

        // Всё в порядке: занимаем место, списываем посещение и запоминаем, с какого абонемента оно списано
        session.incrementParticipants();
        membership.setVisitsLeft(membership.getVisitsLeft() - 1);

        Booking booking = new Booking();
        booking.setClient(client);
        booking.setSession(session);
        booking.setMembership(membership);
        booking.setStatus(BookingStatus.BOOKED);

        groupSessionRepository.save(session);
        membershipRepository.save(membership);
        Booking saved = bookingRepository.save(booking);
        log.info("Клиент {} записан на занятие ID {}. Осталось посещений: {}",
                client.getEmail(), sessionId, membership.getVisitsLeft());
        return saved;
    }

    @Override
    public List<Booking> getMyBookings(String clientEmail) {
        User client = userRepository.findByEmail(clientEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь с email '" + clientEmail + "' не найден"));
        return bookingRepository.findByClientId(client.getId()).stream()
                .sorted(Comparator.comparing((Booking booking) -> booking.getSession().getStartTime()))
                .collect(Collectors.toList());
    }

    /**
     * Отмена записи. Сначала блокируем занятие и только потом читаем запись:
     * так счётчик участников будет свежим, даже если в это время кто-то записывается на то же занятие.
     */
    @Override
    @Transactional
    public void cancelBooking(Long bookingId, String requesterEmail, boolean isStaff) {
        Long sessionId = bookingRepository.findSessionIdByBookingId(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Запись на занятие с ID " + bookingId + " не найдена"));
        GroupSession session = groupSessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Занятие с ID " + sessionId + " не найдено"));
        Booking booking = getBookingById(bookingId);

        if (!isStaff && !booking.getClient().getEmail().equals(requesterEmail)) {
            throw new AccessDeniedException("Клиент может отменить только свою запись");
        }
        if (booking.getStatus() != BookingStatus.BOOKED) {
            throw new BadRequestException("Отменить можно только активную запись. Статус этой записи: "
                    + booking.getStatus().getDisplayName());
        }
        if (!session.getStartTime().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Занятие уже началось, отменить запись нельзя");
        }

        releaseBooking(booking);
        session.decrementParticipants();
        groupSessionRepository.save(session);
        log.info("Запись ID {} отменена, отменил {}", bookingId, requesterEmail);
    }

    @Override
    public List<Booking> getBookingsForSession(Long sessionId, String requesterEmail, boolean isStaff) {
        GroupSession session = findSession(sessionId);
        if (!isStaff) {
            checkSessionBelongsToTrainer(session, requesterEmail);
        }
        return bookingRepository.findBySessionId(sessionId).stream()
                .sorted(Comparator.comparing(Booking::getBookedAt))
                .collect(Collectors.toList());
    }

    @Override
    public Booking markAttendance(Long sessionId, Long clientId, BookingStatus status, String trainerEmail) {
        if (status != BookingStatus.ATTENDED && status != BookingStatus.MISSED) {
            throw new BadRequestException("Посещаемость можно отметить только статусом ATTENDED (пришёл) "
                    + "или MISSED (не пришёл)");
        }
        GroupSession session = findSession(sessionId);
        checkSessionBelongsToTrainer(session, trainerEmail);
        if (session.getStartTime().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Отметить посещаемость можно только после начала занятия");
        }

        Booking booking = bookingRepository.findByClientIdAndSessionIdAndStatus(clientId, sessionId, BookingStatus.BOOKED)
                .orElseThrow(() -> new ResourceNotFoundException("У клиента с ID " + clientId
                        + " нет активной записи на это занятие"));
        booking.setStatus(status);
        Booking saved = bookingRepository.save(booking);
        log.info("Тренер {} отметил посещаемость: занятие ID {}, клиент ID {}, статус {}",
                trainerEmail, sessionId, clientId, status);
        return saved;
    }

    /**
     * Занятие отменяется: отменяем все его активные записи и возвращаем клиентам посещения.
     * Само занятие сохраняет вызывающий метод.
     */
    @Override
    @Transactional
    public void cancelActiveBookingsOfSession(GroupSession session) {
        List<Booking> activeBookings = bookingRepository.findBySessionIdAndStatus(session.getId(), BookingStatus.BOOKED);
        for (Booking booking : activeBookings) {
            releaseBooking(booking);
        }
        session.setCurrentParticipants(0);
        log.info("Занятие ID {} отменено: отменено записей {}, посещения возвращены", session.getId(), activeBookings.size());
    }

    // --- Кастомные методы ---

    @Override
    public List<Booking> getBookingsByClient(Long clientId) {
        return bookingRepository.findByClientId(clientId);
    }

    @Override
    public List<Booking> getBookingsBySession(Long sessionId) {
        return bookingRepository.findBySessionId(sessionId);
    }

    @Override
    public List<Booking> getBookingsByClientAndStatus(Long clientId, BookingStatus status) {
        return bookingRepository.findByClientIdAndStatus(clientId, status);
    }

    @Override
    public boolean isClientBookedForSession(Long clientId, Long sessionId) {
        // Отменённая запись не считается: клиент может записаться на занятие повторно
        return bookingRepository.existsByClientIdAndSessionIdAndStatus(clientId, sessionId, BookingStatus.BOOKED);
    }

    @Override
    public List<Booking> getActiveBookingsForSession(Long sessionId) {
        return bookingRepository.findBySessionIdAndStatus(sessionId, BookingStatus.BOOKED);
    }

    @Override
    public List<Booking> getClientBookingsOverlapping(Long clientId, LocalDateTime start, LocalDateTime end) {
        return bookingRepository.findOverlappingByClient(clientId, BookingStatus.BOOKED, start, end);
    }

    // --- Проверки ---

    private GroupSession findSession(Long sessionId) {
        return groupSessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Занятие с ID " + sessionId + " не найдено"));
    }

    // Тренер может работать только со своими занятиями
    private void checkSessionBelongsToTrainer(GroupSession session, String trainerEmail) {
        if (!session.getTrainer().getEmail().equals(trainerEmail)) {
            throw new AccessDeniedException("Тренер может работать только со своими занятиями");
        }
    }

    // Запись отменена: возвращаем посещение на тот абонемент, с которого оно было списано
    // (у старых записей без абонемента возвращать нечего)
    private void releaseBooking(Booking booking) {
        booking.setStatus(BookingStatus.CANCELLED);
        Membership membership = booking.getMembership();
        if (membership != null) {
            membership.setVisitsLeft(membership.getVisitsLeft() + 1);
            membershipRepository.save(membership);
        }
        bookingRepository.save(booking);
    }

    // Записываться на занятия могут только клиенты
    private CustomerUser findClient(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Пользователь с email '" + email + "' не найден"));
        if (user instanceof CustomerUser) {
            return (CustomerUser) user;
        }
        throw new BadRequestException("Записываться на занятия могут только клиенты (роль CUSTOMER)");
    }

    // Подходит абонемент: действующий, с групповыми занятиями, действует в день занятия и в нём остались посещения.
    // Если таких несколько, берём тот, что раньше истекает
    private Membership findSuitableMembership(Long clientId, LocalDate sessionDate) {
        return membershipRepository.findByClientIdAndIsActiveTrueAndVisitsLeftGreaterThan(clientId, 0).stream()
                .filter(membership -> membership.getAccess().isGroupAccess())
                .filter(membership -> !sessionDate.isBefore(membership.getStartDate())
                        && !sessionDate.isAfter(membership.getEndDate()))
                .min(Comparator.comparing(Membership::getEndDate))
                .orElseThrow(() -> new MembershipRequiredException("У вас нет подходящего абонемента для записи на это занятие. "
                        + "Нужен действующий абонемент с групповыми занятиями, в котором остались посещения "
                        + "и который действует в день занятия. Оформите абонемент у менеджера"));
    }
}