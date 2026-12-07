package com.smarthrms.exception;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import jakarta.persistence.EntityNotFoundException;
import java.util.Map;
@RestControllerAdvice
public class GlobalExceptionHandler {
    private ResponseEntity<Map<String,String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message == null ? status.getReasonPhrase() : message));
    }
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String,String>> bad(IllegalArgumentException ex) { return error(HttpStatus.BAD_REQUEST, ex.getMessage()); }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String,String>> validation(MethodArgumentNotValidException ex) { return error(HttpStatus.BAD_REQUEST, ex.getBindingResult().getFieldErrors().stream().map(e -> e.getField()+": "+e.getDefaultMessage()).collect(java.util.stream.Collectors.joining("; "))); }
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<Map<String,String>> auth() { return error(HttpStatus.UNAUTHORIZED, "Authentication failed"); }
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String,String>> denied() { return error(HttpStatus.FORBIDDEN, "Access denied"); }
    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<Map<String,String>> missing(EntityNotFoundException ex) { return error(HttpStatus.NOT_FOUND, ex.getMessage()); }
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String,String>> conflict(IllegalStateException ex) { return error(HttpStatus.CONFLICT, ex.getMessage()); }
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String,String>> integrity() { return error(HttpStatus.CONFLICT, "Database constraint violation"); }
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String,String>> upload() { return error(HttpStatus.PAYLOAD_TOO_LARGE, "File too large"); }
}