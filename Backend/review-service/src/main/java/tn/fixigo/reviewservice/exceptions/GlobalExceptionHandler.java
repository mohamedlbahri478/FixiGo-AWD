package tn.fixigo.reviewservice.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {
    public static class NotFoundException extends RuntimeException { public NotFoundException(String m) { super(m); } }
    public static class BusinessRuleException extends RuntimeException { public BusinessRuleException(String m) { super(m); } }
    public static class ConflictException extends RuntimeException { public ConflictException(String m) { super(m); } }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<Map<String, Object>> nf(NotFoundException e) { return err(HttpStatus.NOT_FOUND, e.getMessage()); }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<Map<String, Object>> br(BusinessRuleException e) { return err(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage()); }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<Map<String, Object>> cf(ConflictException e) { return err(HttpStatus.CONFLICT, e.getMessage()); }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> val(MethodArgumentNotValidException e) {
        return err(HttpStatus.BAD_REQUEST, "Donnees invalides");
    }

    private ResponseEntity<Map<String, Object>> err(HttpStatus s, String m) {
        return ResponseEntity.status(s).body(Map.of("timestamp", Instant.now().toString(), "status", s.value(), "error", s.getReasonPhrase(), "message", m));
    }
}
