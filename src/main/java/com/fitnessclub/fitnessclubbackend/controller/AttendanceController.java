package com.fitnessclub.fitnessclubbackend.controller;

import com.fitnessclub.fitnessclubbackend.exception.ErrorResponse;
import com.fitnessclub.fitnessclubbackend.model.membership.Booking;
import com.fitnessclub.fitnessclubbackend.model.membership.BookingStatus;
import com.fitnessclub.fitnessclubbackend.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/sessions")
@Tag(name = "Bookings", description = "Запись клиентов на групповые занятия")
public class AttendanceController {

    private final BookingService bookingService;

    @Autowired
    public AttendanceController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    /**
     * POST /api/sessions/{sessionId}/attendance/{clientId} — отметить посещаемость
     * Только TRAINER и только для своего занятия
     */
    @PostMapping("/{sessionId}/attendance/{clientId}")
    @PreAuthorize("hasRole('TRAINER')")
    @Operation(summary = "Отметить посещаемость (для тренера)",
            description = "Тренер отмечает, пришёл ли клиент на его занятие: ATTENDED (пришёл, по умолчанию) или "
                    + "MISSED (не пришёл). Отметить можно только после начала занятия и только для клиента "
                    + "с активной записью. При MISSED посещение не возвращается. Только TRAINER и только для своего занятия")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Посещаемость отмечена"),
            @ApiResponse(responseCode = "400", description = "Неверный статус или занятие ещё не началось",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "Это занятие другого тренера",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Занятия нет или у клиента нет активной записи на него",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<Booking> markAttendance(
            @Parameter(description = "ID занятия", example = "1") @PathVariable Long sessionId,
            @Parameter(description = "ID клиента", example = "3") @PathVariable Long clientId,
            @Parameter(description = "Что отметить: ATTENDED (пришёл) или MISSED (не пришёл)")
            @RequestParam(defaultValue = "ATTENDED") BookingStatus status,
            Principal principal) {
        return ResponseEntity.ok(bookingService.markAttendance(sessionId, clientId, status, principal.getName()));
    }
}