// Исключение "На занятии нет свободных мест"
package com.fitnessclub.fitnessclubbackend.exception;

// Наследуемся от BadRequestException: обработчик ошибок сам вернёт 400
public class SessionFullException extends BadRequestException {

    public SessionFullException(String message) {
        super(message);
    }
}