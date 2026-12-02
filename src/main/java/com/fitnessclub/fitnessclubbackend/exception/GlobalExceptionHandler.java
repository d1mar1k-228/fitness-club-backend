package com.fitnessclub.fitnessclubbackend.exception;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@Slf4j
@RestControllerAdvice 
public class GlobalExceptionHandler {

    // Отдельный логгер для аудита безопасности: его сообщения попадают в logs/security.log
    private static final Logger securityLog = LoggerFactory.getLogger("SECURITY");

    // Если вылетело ResourceNotFoundException -> 404 Not Found
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleResourceNotFound(ResourceNotFoundException ex) {
        log.warn("Не найдено: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse(
            HttpStatus.NOT_FOUND.value(), // 404
            ex.getMessage()               // Текст из исключения
        );
        return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
    }

    // Если вылетело BadRequestException -> 400 Bad Request
    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ErrorResponse> handleBadRequest(BadRequestException ex) {
        log.warn("Некорректный запрос: {}", ex.getMessage());
        ErrorResponse error = new ErrorResponse(
            HttpStatus.BAD_REQUEST.value(), // 400
            ex.getMessage()
        );
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    // Не прошла проверка полей запроса (@Valid) -> 400 Bad Request
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String details = ex.getBindingResult().getFieldErrors().stream()
            .map(fieldError -> "поле '" + fieldError.getField() + "': " + fieldError.getDefaultMessage())
            .collect(Collectors.joining("; "));
        ErrorResponse error = new ErrorResponse(
            HttpStatus.BAD_REQUEST.value(),
            "Некорректные данные запроса: " + details
        );
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    // Тело запроса не удалось прочитать (битый JSON, неизвестное значение enum, неверный формат даты) -> 400
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex) {
        ErrorResponse error = new ErrorResponse(
            HttpStatus.BAD_REQUEST.value(),
            "Не удалось прочитать тело запроса. Проверьте, что это корректный JSON, "
                + "значения полей из списка допустимых (например, роль или специализация) "
                + "и даты в формате 2030-01-31T18:00:00"
        );
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    // Параметр запроса или пути нельзя преобразовать к нужному типу (например, /api/memberships/abc) -> 400
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        Class<?> requiredType = ex.getRequiredType();
        String hint = "";
        if (requiredType != null && requiredType.isEnum()) {
            hint = ". Допустимые значения: " + Arrays.toString(requiredType.getEnumConstants());
        } else if (requiredType != null) {
            hint = ". Ожидается значение типа " + requiredType.getSimpleName();
        }
        ErrorResponse error = new ErrorResponse(
            HttpStatus.BAD_REQUEST.value(),
            "Параметр '" + ex.getName() + "' имеет неверный формат" + hint
        );
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    // Не передан обязательный параметр запроса -> 400
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParameter(MissingServletRequestParameterException ex) {
        ErrorResponse error = new ErrorResponse(
            HttpStatus.BAD_REQUEST.value(),
            "Не указан обязательный параметр '" + ex.getParameterName() + "' (тип " + ex.getParameterType() + ")"
        );
        return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
    }

    // Такого адреса в API нет -> 404
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex) {
        ErrorResponse error = new ErrorResponse(
            HttpStatus.NOT_FOUND.value(),
            "Адрес не найден: /" + ex.getResourcePath() + ". Проверьте URL по документации Swagger"
        );
        return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
    }

    // Для этого адреса не поддерживается такой HTTP-метод -> 405
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        Set<HttpMethod> supported = ex.getSupportedHttpMethods();
        String hint = "";
        if (supported != null && !supported.isEmpty()) {
            hint = ". Допустимые методы: " + supported.stream().map(HttpMethod::name).collect(Collectors.joining(", "));
        }
        ErrorResponse error = new ErrorResponse(
            HttpStatus.METHOD_NOT_ALLOWED.value(),
            "Метод " + ex.getMethod() + " не поддерживается для этого адреса" + hint
        );
        return new ResponseEntity<>(error, HttpStatus.METHOD_NOT_ALLOWED);
    }

        // Обработка ошибки "Недостаточно прав" (403)
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAccessDeniedException(AccessDeniedException ex, HttpServletRequest request) {
        // Аудит: кто, с какой ролью и куда пытался попасть
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String user = (authentication != null) ? authentication.getName() : "неизвестный";
        String roles = (authentication != null) ? authentication.getAuthorities().toString() : "[]";
        securityLog.warn("Пользователь {} с ролью {} попытался выполнить {} {}, но получил отказ",
                user, roles, request.getMethod(), request.getRequestURI());

        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", HttpStatus.FORBIDDEN.value());
        body.put("error", "Forbidden");
        body.put("message", "У вас недостаточно прав для выполнения этого действия: " + ex.getMessage());

        return new ResponseEntity<>(body, HttpStatus.FORBIDDEN);
    }

    // Обработка ошибки "Не авторизован" (401)
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String, Object>> handleAuthenticationException(AuthenticationException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", HttpStatus.UNAUTHORIZED.value());
        body.put("error", "Unauthorized");
        body.put("message", "Требуется авторизация: " + ex.getMessage());

        return new ResponseEntity<>(body, HttpStatus.UNAUTHORIZED);
    }
}