// Исключение "Нет подходящего абонемента"
package com.fitnessclub.fitnessclubbackend.exception;

// Наследуемся от BadRequestException: обработчик ошибок сам вернёт 400
public class MembershipRequiredException extends BadRequestException {

    public MembershipRequiredException(String message) {
        super(message);
    }
}