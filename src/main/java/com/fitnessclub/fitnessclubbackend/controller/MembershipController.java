package com.fitnessclub.fitnessclubbackend.controller;

import com.fitnessclub.fitnessclubbackend.model.membership.Membership;
import com.fitnessclub.fitnessclubbackend.service.MembershipService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/memberships")
@Tag(name = "Memberships", description = "Абонементы клиентов")
public class MembershipController {

    private final MembershipService membershipService;

    @Autowired
    public MembershipController(MembershipService membershipService) {
        this.membershipService = membershipService;
    }

    /**
     * GET /api/memberships — получить все абонементы
     * Доступно всем авторизованным пользователям
     */
    @GetMapping
    @Operation(summary = "Список всех абонементов", description = "Доступно всем авторизованным пользователям")
    @ApiResponse(responseCode = "200", description = "Список абонементов (может быть пустым)")
    public ResponseEntity<List<Membership>> getAllMemberships() {
        return ResponseEntity.ok(membershipService.getAllMemberships());
    }

    /**
     * GET /api/memberships/{id} — получить абонемент по ID
     * Доступно всем авторизованным пользователям
     */
    @GetMapping("/{id}")
    @Operation(summary = "Абонемент по ID", description = "Доступно всем авторизованным пользователям")
    @ApiResponse(responseCode = "200", description = "Абонемент найден")
    @ApiResponse(responseCode = "404", description = "Абонемента с таким ID нет")
    public ResponseEntity<Membership> getMembershipById(
            @Parameter(description = "ID абонемента", example = "1") @PathVariable Long id) {
        return membershipService.getMembershipById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * POST /api/memberships — создать новый абонемент
     * Только ADMIN и MANAGER
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Создать абонемент",
            description = "Клиента достаточно указать по ID: {\"id\": 3} (это должен быть пользователь с ролью CUSTOMER). "
                    + "Для тренажёрного зала (GYM_ONLY) посещений -1 (безлимит). Только ADMIN и MANAGER")
    @ApiResponse(responseCode = "201", description = "Абонемент создан")
    @ApiResponse(responseCode = "400", description = "Не заполнены обязательные поля, неверное значение поля "
            + "или указанный пользователь не является клиентом")
    @ApiResponse(responseCode = "404", description = "Клиента с таким ID нет")
    public ResponseEntity<Membership> createMembership(@Valid @RequestBody Membership membership) {
        Membership created = membershipService.createMembership(membership);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * PUT /api/memberships/{id} — обновить абонемент
     * Только ADMIN и MANAGER
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Изменить абонемент", description = "Заменяет данные абонемента. Только ADMIN и MANAGER")
    @ApiResponse(responseCode = "200", description = "Абонемент изменён")
    @ApiResponse(responseCode = "400", description = "Не заполнены обязательные поля, неверное значение поля "
            + "или указанный пользователь не является клиентом")
    @ApiResponse(responseCode = "404", description = "Абонемента или клиента с таким ID нет")
    public ResponseEntity<Membership> updateMembership(
            @Parameter(description = "ID абонемента", example = "1") @PathVariable Long id,
            @Valid @RequestBody Membership membership) {
        Membership updated = membershipService.updateMembership(id, membership);
        return ResponseEntity.ok(updated);
    }

    /**
     * DELETE /api/memberships/{id} — удалить абонемент
     * Только ADMIN
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Удалить абонемент", description = "Только ADMIN")
    @ApiResponse(responseCode = "204", description = "Абонемент удалён")
    @ApiResponse(responseCode = "404", description = "Абонемента с таким ID нет")
    public ResponseEntity<Void> deleteMembership(
            @Parameter(description = "ID абонемента", example = "1") @PathVariable Long id) {
        membershipService.deleteMembership(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * GET /api/memberships/filter?visitsLeft=10 — фильтрация по остатку визитов
     * Доступно всем авторизованным пользователям
     */
    @GetMapping("/filter")
    @Operation(summary = "Абонементы с малым остатком посещений",
            description = "Возвращает абонементы, в которых осталось меньше указанного числа посещений. "
                    + "Доступно всем авторизованным пользователям")
    @ApiResponse(responseCode = "200", description = "Список абонементов (может быть пустым)")
    @ApiResponse(responseCode = "400", description = "Параметр visitsLeft не указан или не является числом")
    public ResponseEntity<List<Membership>> getMembershipsByVisitsLeft(
            @Parameter(description = "Показать абонементы, где посещений осталось меньше этого числа", example = "5")
            @RequestParam int visitsLeft) {
        return ResponseEntity.ok(membershipService.getMembershipsByVisitsLeftLessThan(visitsLeft));
    }
}