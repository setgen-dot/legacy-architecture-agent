package ru.legacyarch.exception;

public class AnalysisQueueFullException extends RuntimeException {
    public AnalysisQueueFullException() {
        super("Очередь анализа заполнена. Повторите запрос позже.");
    }
}
