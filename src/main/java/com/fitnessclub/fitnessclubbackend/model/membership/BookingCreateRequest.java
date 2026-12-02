package com.fitnessclub.fitnessclubbackend.model.membership;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "Запрос на запись клиента на групповое занятие. Клиент определяется по логину, а не по телу запроса")
public class BookingCreateRequest {

    @NotNull(message = "не указано занятие")
    @Schema(description = "ID занятия, на которое нужно записаться", example = "1")
    private Long sessionId;
}