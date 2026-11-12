package ru.legacyarch.exception;

public class ApplicationInitializingException extends RuntimeException {
    public ApplicationInitializingException() {
        super("Приложение ещё запускается. Повторите запрос позже.");
    }
}
