// Исключение "Клиент уже записан на это занятие"
package com.fitnessclub.fitnessclubbackend.exception;

// Наследуемся от BadRequestException: обработчик ошибок сам вернёт 400
public class DuplicateBookingException extends BadRequestException {

    public DuplicateBookingException(String message) {
        super(message);
    }
}