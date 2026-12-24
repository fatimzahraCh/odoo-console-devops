package ma.emsi.odooassistant.config;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import ma.emsi.odooassistant.odoo.exception.OdooException;

@RestControllerAdvice
public class OdooExceptionHandler {

    @ExceptionHandler(OdooException.class)
    public ResponseEntity<Map<String, Object>> handleOdoo(OdooException ex) {
        return buildError(ex.getStatus(), ex.getMessage());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleResponseStatus(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        String error = status != null ? status.name() : String.valueOf(ex.getStatusCode().value());
        String message = ex.getReason() != null ? ex.getReason() : ex.getMessage();
        return buildError(ex.getStatusCode().value(), error, message);
    }

    private ResponseEntity<Map<String, Object>> buildError(HttpStatus status, String message) {
        return buildError(status.value(), status.name(), message);
    }

    private ResponseEntity<Map<String, Object>> buildError(int statusCode, String error, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", error);
        body.put("message", message);
        return ResponseEntity.status(statusCode).body(body);
    }
}
