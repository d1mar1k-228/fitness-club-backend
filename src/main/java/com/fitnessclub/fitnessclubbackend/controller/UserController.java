package com.fitnessclub.fitnessclubbackend.controller;

import com.fitnessclub.fitnessclubbackend.model.user.User;
import com.fitnessclub.fitnessclubbackend.model.user.UserCreateRequest;
import com.fitnessclub.fitnessclubbackend.service.UserService;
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

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Users", description = "Пользователи и роли (список - ADMIN и MANAGER, создание и удаление - только ADMIN, "
        + "данные о себе - любая роль)")
public class UserController {

    private final UserService userService;

    @Autowired
    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * GET /api/users — получить всех пользователей
     * ADMIN и MANAGER (менеджеру нужен список клиентов и тренеров)
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @Operation(summary = "Список всех пользователей",
            description = "Пароли в ответе не возвращаются. Только ADMIN и MANAGER")
    @ApiResponse(responseCode = "200", description = "Список пользователей (может быть пустым)")
    public ResponseEntity<List<User>> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }

    /**
     * GET /api/users/me — данные того, кто сейчас вошёл
     * Любая роль (консольный клиент по ней выбирает меню)
     */
    @GetMapping("/me")
    @Operation(summary = "Данные о себе",
            description = "Возвращает вошедшего пользователя, в том числе его роль. Доступно любой роли")
    @ApiResponse(responseCode = "200", description = "Данные текущего пользователя")
    public ResponseEntity<User> getCurrentUser(Principal principal) {
        return ResponseEntity.ok(userService.getUserByEmail(principal.getName()));
    }

    /**
     * POST /api/users — создать нового пользователя
     * Только ADMIN
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Создать пользователя",
            description = "Роль определяет тип пользователя. Для роли TRAINER обязательно указать специализацию. "
                    + "Пароль сохраняется в зашифрованном виде. Только ADMIN")
    @ApiResponse(responseCode = "201", description = "Пользователь создан")
    @ApiResponse(responseCode = "400", description = "Не заполнены обязательные поля, неверная роль, "
            + "email уже занят или для тренера не указана специализация")
    public ResponseEntity<User> createUser(@Valid @RequestBody UserCreateRequest request) {
        User created = userService.createUserFromRequest(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * DELETE /api/users/{id} — удалить пользователя
     * Только ADMIN
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Удалить пользователя", description = "Вместе с пользователем удаляются его абонементы и записи. Только ADMIN")
    @ApiResponse(responseCode = "204", description = "Пользователь удалён")
    @ApiResponse(responseCode = "404", description = "Пользователя с таким ID нет")
    public ResponseEntity<Void> deleteUser(
            @Parameter(description = "ID пользователя", example = "5") @PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }
}