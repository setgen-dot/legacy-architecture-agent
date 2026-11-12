package ru.legacyarch.exception;

import java.util.UUID;

public class AnalysisRunNotFoundException extends RuntimeException {
    public AnalysisRunNotFoundException(UUID id) {
        super("Запуск анализа не найден: " + id);
    }
}
