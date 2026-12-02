package com.fitnessclub.fitnessclubbackend.controller;

import com.fitnessclub.fitnessclubbackend.exception.ErrorResponse;
import com.fitnessclub.fitnessclubbackend.model.membership.GroupSession;
import com.fitnessclub.fitnessclubbackend.model.membership.GroupSessionRequest;
import com.fitnessclub.fitnessclubbackend.model.membership.SessionStatus;
import com.fitnessclub.fitnessclubbackend.model.user.TrainerSpecialization;
import com.fitnessclub.fitnessclubbackend.service.GroupSessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/sessions")
@Tag(name = "Sessions", description = "Расписание групповых занятий")
public class GroupSessionController {

    private final GroupSessionService groupSessionService;

    @Autowired
    public GroupSessionController(GroupSessionService groupSessionService) {
        this.groupSessionService = groupSessionService;
    }

    /**
     * GET /api/sessions — расписание занятий с фильтрами
     * Доступно всем авторизованным пользователям
     */
    @GetMapping
    @Operation(summary = "Расписание занятий",
            description = "Без параметров возвращает предстоящие запланированные занятия, отсортированные по времени начала. "
                    + "Фильтры можно комбинировать. Доступно всем авторизованным пользователям")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Список занятий (может быть пустым)"),
            @ApiResponse(responseCode = "400", description = "Параметр фильтра указан в неверном формате",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<List<GroupSession>> getSessions(
            @Parameter(description = "ID тренера", example = "4")
            @RequestParam(required = false) Long trainerId,
            @Parameter(description = "Тип занятия")
            @RequestParam(required = false) TrainerSpecialization type,
            @Parameter(description = "Показать занятия только этого дня (формат 2030-01-31)", example = "2030-01-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Показывать только занятия со свободными местами")
            @RequestParam(defaultValue = "false") boolean onlyAvailable,
            @Parameter(description = "Статус занятия (по умолчанию SCHEDULED)")
            @RequestParam(required = false) SessionStatus status) {
        return ResponseEntity.ok(groupSessionService.searchSessions(trainerId, type, date, onlyAvailable, status));
    }

    /**
     * GET /api/sessions/my — занятия вошедшего тренера
     * Только TRAINER
     */
    @GetMapping("/my")
    @PreAuthorize("hasRole('TRAINER')")
    @Operation(summary = "Мои занятия (для тренера)",
            description = "Все занятия вошедшего тренера, отсортированные по времени начала. Только TRAINER")
    @ApiResponse(responseCode = "200", description = "Список занятий тренера (может быть пустым)")
    public ResponseEntity<List<GroupSession>> getMySessions(Principal principal) {
        return ResponseEntity.ok(groupSessionService.getSessionsForTrainer(principal.getName()));
    }

    /**
     * GET /api/sessions/{id} — получить занятие по ID
     * Доступно всем авторизованным пользователям
     */
    @GetMapping("/{id}")
    @Operation(summary = "Занятие по ID", description = "Доступно всем авторизованным пользователям")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Занятие найдено"),
            @ApiResponse(responseCode = "404", description = "Занятия с таким ID нет",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<GroupSession> getSessionById(
            @Parameter(description = "ID занятия", example = "1") @PathVariable Long id) {
        return ResponseEntity.ok(groupSessionService.getSessionById(id));
    }

    /**
     * POST /api/sessions — создать занятие
     * Только ADMIN и MANAGER
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Создать занятие",
            description = "Проверяется, что тренер существует, конец позже начала, начало в будущем и у тренера нет "
                    + "другого занятия в это время. Только ADMIN и MANAGER")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Занятие создано"),
            @ApiResponse(responseCode = "400", description = "Неверные данные: пустые поля, неверное время, "
                    + "пользователь не тренер или время тренера занято",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Тренера с таким ID нет",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<GroupSession> createSession(@Valid @RequestBody GroupSessionRequest request) {
        GroupSession created = groupSessionService.createSession(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * PUT /api/sessions/{id} — изменить занятие
     * Только ADMIN и MANAGER
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Изменить занятие",
            description = "Менять можно только запланированное занятие. Максимум участников нельзя сделать меньше "
                    + "числа уже записавшихся. Только ADMIN и MANAGER")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Занятие изменено"),
            @ApiResponse(responseCode = "400", description = "Неверные данные или занятие уже нельзя менять",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Занятия или тренера с таким ID нет",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<GroupSession> updateSession(
            @Parameter(description = "ID занятия", example = "1") @PathVariable Long id,
            @Valid @RequestBody GroupSessionRequest request) {
        return ResponseEntity.ok(groupSessionService.updateSession(id, request));
    }

    /**
     * DELETE /api/sessions/{id} — отменить занятие
     * Только ADMIN и MANAGER
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Отменить занятие",
            description = "Занятие не удаляется, а получает статус CANCELLED, чтобы сохранилась история. "
                    + "Все активные записи на это занятие отменяются, клиентам возвращаются посещения. "
                    + "Только ADMIN и MANAGER")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Занятие отменено"),
            @ApiResponse(responseCode = "400", description = "Занятие уже отменено или завершено",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Занятия с таким ID нет",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    public ResponseEntity<Void> cancelSession(
            @Parameter(description = "ID занятия", example = "1") @PathVariable Long id) {
        groupSessionService.cancelSession(id);
        return ResponseEntity.noContent().build();
    }
}