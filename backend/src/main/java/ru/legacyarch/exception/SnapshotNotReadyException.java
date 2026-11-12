package ru.legacyarch.exception;

public class SnapshotNotReadyException extends RuntimeException {
    public SnapshotNotReadyException() {
        super("Снимок исходного кода ещё не создан.");
    }
}
