package com.fitnessclub.fitnessclubbackend.controller;

import com.fitnessclub.fitnessclubbackend.exception.ErrorResponse;
import com.fitnessclub.fitnessclubbackend.model.membership.Booking;
import com.fitnessclub.fitnessclubbackend.model.membership.BookingCreateRequest;
import com.fitnessclub.fitnessclubbackend.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/bookings")
@Tag(name = "Bookings", description = "Запись клиентов на групповые занятия")
public class BookingController {

    private final BookingService bookingService;

    @Autowired
    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    /**
     * POST /api/bookings — записаться на занятие
     * Только CUSTOMER. Клиент определяется по логину, а не по телу запроса
     */
    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Записаться на занятие",
            description = "Клиент определяется по логину. Проверяется по порядку: занятие существует, запланировано и "
                    + "ещё не началось; клиент на него не записан; есть свободные места; есть подходящий абонемент "
                    + "(действующий, с групповыми занятиями, действует в день занятия, остались посещения); "
                    + "нет другой записи на это время. При успехе с абонемента списывается одно посещение. "
                    + "Только CUSTOMER")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Запись создана, посещение списано"),
            @ApiResponse(responseCode = "400", description = "Запись невозможна: пустое тело, занятие отменено или "
                    + "уже началось, клиент уже записан, нет мест, нет подходящего абонемента или время занято",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Занятия с таким ID нет",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<Booking> bookSession(@Valid @RequestBody BookingCreateRequest request, Principal principal) {
        Booking booking = bookingService.bookSession(principal.getName(), request.getSessionId());
        return ResponseEntity.status(HttpStatus.CREATED).body(booking);
    }

    /**
     * GET /api/bookings/my — записи вошедшего клиента
     * Только CUSTOMER
     */
    @GetMapping("/my")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Мои записи (для клиента)",
            description = "Все записи вошедшего клиента (в том числе отменённые), отсортированные по времени занятия. "
                    + "Только CUSTOMER")
    @ApiResponse(responseCode = "200", description = "Список записей клиента (может быть пустым)")
    public ResponseEntity<List<Booking>> getMyBookings(Principal principal) {
        return ResponseEntity.ok(bookingService.getMyBookings(principal.getName()));
    }

    /**
     * DELETE /api/bookings/{id} — отменить запись
     * CUSTOMER (только свою), ADMIN и MANAGER (любую)
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN', 'MANAGER')")
    @Operation(summary = "Отменить запись",
            description = "Клиент отменяет свою запись, ADMIN и MANAGER - любую. Отменить можно только активную запись "
                    + "и только до начала занятия. Место освобождается, посещение возвращается на абонемент, "
                    + "с которого оно было списано")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Запись отменена, посещение возвращено"),
            @ApiResponse(responseCode = "400", description = "Запись уже не активна или занятие уже началось",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Клиент пытается отменить чужую запись",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Записи с таким ID нет",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<Void> cancelBooking(
            @Parameter(description = "ID записи", example = "1") @PathVariable Long id,
            Authentication authentication) {
        bookingService.cancelBooking(id, authentication.getName(), isStaff(authentication));
        return ResponseEntity.noContent().build();
    }

    /**
     * GET /api/bookings/session/{sessionId} — кто записан на занятие
     * ADMIN и MANAGER (любое занятие), TRAINER (только своё)
     */
    @GetMapping("/session/{sessionId}")
    @PreAuthorize("hasAnyRole('TRAINER', 'ADMIN', 'MANAGER')")
    @Operation(summary = "Кто записан на занятие",
            description = "Все записи на занятие со статусами, в том числе отменённые, по времени записи. "
                    + "ADMIN и MANAGER видят любое занятие, TRAINER - только своё")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Список записей на занятие (может быть пустым)"),
            @ApiResponse(responseCode = "403", description = "Тренер запрашивает чужое занятие",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Занятия с таким ID нет",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<List<Booking>> getBookingsForSession(
            @Parameter(description = "ID занятия", example = "1") @PathVariable Long sessionId,
            Authentication authentication) {
        return ResponseEntity.ok(bookingService.getBookingsForSession(
                sessionId, authentication.getName(), isStaff(authentication)));
    }

    // Сотрудники (ADMIN и MANAGER) могут работать с чужими записями
    private boolean isStaff(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role -> role.equals("ROLE_ADMIN") || role.equals("ROLE_MANAGER"));
    }
}