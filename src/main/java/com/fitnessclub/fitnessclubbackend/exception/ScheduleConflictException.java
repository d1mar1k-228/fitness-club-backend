// Исключение "Пересечение по времени" (например, у тренера уже есть занятие в это время)
package com.fitnessclub.fitnessclubbackend.exception;

// Наследуемся от BadRequestException: обработчик ошибок сам вернёт 400
public class ScheduleConflictException extends BadRequestException {

    public ScheduleConflictException(String message) {
        super(message);
    }
}