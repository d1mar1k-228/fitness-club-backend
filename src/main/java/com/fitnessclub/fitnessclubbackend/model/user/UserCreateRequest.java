package com.fitnessclub.fitnessclubbackend.model.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "Данные для создания пользователя")
public class UserCreateRequest {

    @NotBlank(message = "не указано имя")
    @Schema(description = "Имя", example = "Мария")
    private String firstName;

    @NotBlank(message = "не указана фамилия")
    @Schema(description = "Фамилия", example = "Иванова")
    private String lastName;

    @NotBlank(message = "не указан email")
    @Schema(description = "Email, он же логин для входа. Должен быть уникальным", example = "maria@fitness.ru")
    private String email;

    @NotBlank(message = "не указан пароль")
    @Schema(description = "Пароль (хранится в зашифрованном виде)", example = "maria123")
    private String password;

    @NotNull(message = "не указана роль")
    @Schema(description = "Роль пользователя", example = "CUSTOMER")
    private UserRole role;

    @Schema(description = "Специализация. Обязательна только для роли TRAINER", example = "YOGA")
    private TrainerSpecialization specialization; // Только для TRAINER
}