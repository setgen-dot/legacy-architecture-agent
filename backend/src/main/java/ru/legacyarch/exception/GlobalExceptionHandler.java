package ru.legacyarch.exception;

import java.nio.file.AccessDeniedException;
import java.nio.file.NoSuchFileException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import ru.legacyarch.dto.response.ErrorResponse;
import ru.legacyarch.dto.response.FieldErrorResponse;
import ru.legacyarch.dto.response.ValidationErrorResponse;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ValidationErrorResponse> handleValidationErrors(MethodArgumentNotValidException exception) {
        List<FieldErrorResponse> errors = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> new FieldErrorResponse(error.getField(), error.getDefaultMessage()))
                .toList();

        return ResponseEntity.badRequest().body(new ValidationErrorResponse(errors));
    }

    @ExceptionHandler(ProjectNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleProjectNotFound(ProjectNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse("PROJECT_NOT_FOUND", exception.getMessage()));
    }

    @ExceptionHandler(AnalysisRunNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleAnalysisRunNotFound(AnalysisRunNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse("ANALYSIS_RUN_NOT_FOUND", exception.getMessage()));
    }

    @ExceptionHandler(AnalysisQueueFullException.class)
    public ResponseEntity<ErrorResponse> handleQueueFull(AnalysisQueueFullException exception) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .body(new ErrorResponse("ANALYSIS_QUEUE_FULL", exception.getMessage()));
    }

    @ExceptionHandler(ApplicationInitializingException.class)
    public ResponseEntity<ErrorResponse> handleInitializing(ApplicationInitializingException exception) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ErrorResponse("APPLICATION_INITIALIZING", exception.getMessage()));
    }

    @ExceptionHandler(AnalysisNotCompletedException.class)
    public ResponseEntity<ErrorResponse> handleAnalysisNotCompleted(AnalysisNotCompletedException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse("ANALYSIS_NOT_COMPLETED", exception.getMessage()));
    }

    @ExceptionHandler(SnapshotNotReadyException.class)
    public ResponseEntity<ErrorResponse> handleSnapshotNotReady(SnapshotNotReadyException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse("SNAPSHOT_NOT_READY", exception.getMessage()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleUploadTooLarge(MaxUploadSizeExceededException exception) {
        return ResponseEntity.status(413)
                .body(new ErrorResponse("ARCHIVE_TOO_LARGE", "Размер ZIP превышает 25 МиБ."));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleInvalidArgument(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(new ErrorResponse("INVALID_ARGUMENT", exception.getMessage()));
    }

    @ExceptionHandler({NoSuchFileException.class, AccessDeniedException.class})
    public ResponseEntity<ErrorResponse> handleUnavailableSource(Exception exception) {
        return ResponseEntity.badRequest().body(new ErrorResponse("SOURCE_NOT_AVAILABLE", "Исходный каталог или файл недоступен."));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorResponse> handleMalformedRequest(Exception exception) {
        return ResponseEntity.badRequest().body(new ErrorResponse("INVALID_REQUEST", "Некорректное тело запроса или формат параметра."));
    }
}
