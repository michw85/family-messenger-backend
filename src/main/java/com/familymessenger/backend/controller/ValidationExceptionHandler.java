package com.familymessenger.backend.controller;

import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * Отвечает на непройденную валидацию текстом причины. Без этого обработчика
 * Spring писал в журнал отклонённые значения полей, включая пароли в открытом
 * виде, а приложение не получало причину и показывало "Неверный или истёкший код".
 * Само исключение нельзя логировать: его текст содержит введённые значения.
 * Answers failed validation with the reason as text. Without this handler
 * Spring logged the rejected field values, including plaintext passwords, and
 * the app got no reason and showed "Invalid or expired code". Never log the
 * exception itself: its message contains the submitted values.
 */
@RestControllerAdvice
public class ValidationExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<String> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getAllErrors().stream()
                .map(DefaultMessageSourceResolvable::getDefaultMessage)
                .distinct()
                .sorted()
                .collect(Collectors.joining("\n"));
        return ResponseEntity.badRequest().body(message);
    }
}
