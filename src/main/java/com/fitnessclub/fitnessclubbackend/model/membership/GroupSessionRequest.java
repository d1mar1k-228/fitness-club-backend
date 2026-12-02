package com.fitnessclub.fitnessclubbackend.model.membership;

import com.fitnessclub.fitnessclubbackend.model.user.TrainerSpecialization;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "Данные для создания или изменения группового занятия")
public class GroupSessionRequest {

    @NotNull(message = "не указан тренер")
    @Schema(description = "ID тренера (пользователь с ролью TRAINER)", example = "4")
    private Long trainerId;

    @NotNull(message = "не указан тип занятия")
    @Schema(description = "Тип занятия (из списка специализаций)", example = "CROSSFIT")
    private TrainerSpecialization sessionType;

    @NotNull(message = "не указано время начала")
    @Schema(implementation = String.class, description = "Время начала занятия (формат ISO)", example = "2030-01-31T18:00:00")
    private LocalDateTime startTime;

    @NotNull(message = "не указано время окончания")
    @Schema(implementation = String.class, description = "Время окончания занятия (формат ISO), должно быть позже начала", example = "2030-01-31T19:00:00")
    private LocalDateTime endTime;

    @NotNull(message = "не указан максимум участников")
    @Min(value = 1, message = "должно быть не меньше 1")
    @Schema(description = "Максимальное число участников", example = "15")
    private Integer maxParticipants;
}