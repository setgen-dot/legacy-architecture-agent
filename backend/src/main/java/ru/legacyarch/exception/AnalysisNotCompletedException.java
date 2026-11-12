package ru.legacyarch.exception;

public class AnalysisNotCompletedException extends RuntimeException {
    public AnalysisNotCompletedException() {
        super("Отчёт доступен только после успешного завершения анализа.");
    }
}
