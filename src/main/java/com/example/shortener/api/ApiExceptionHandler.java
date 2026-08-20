package com.example.shortener.api;

import com.example.shortener.service.ServiceException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestControllerAdvice
public class ApiExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private final HttpServletRequest request;
    public ApiExceptionHandler(HttpServletRequest request) { this.request = request; }
    @ExceptionHandler(ServiceException.class)
    ResponseEntity<Models.ErrorBody> service(ServiceException error) {
        return ResponseEntity.status(error.status).body(body(error.code, error.getMessage()));
    }
    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    ResponseEntity<Models.ErrorBody> bad(Exception ignored) {
        return ResponseEntity.badRequest().body(body("invalid_request", "Request body is invalid"));
    }
    @ExceptionHandler(Exception.class)
    ResponseEntity<Models.ErrorBody> unexpected(Exception error) {
        LOG.error("Unhandled request failure; requestId={}", request.getAttribute("requestId"), error);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body("internal_error", "An unexpected error occurred"));
    }
    private Models.ErrorBody body(String code, String message) {
        Object id = request.getAttribute("requestId");
        return new Models.ErrorBody(new Models.ErrorDetail(code, message, id == null ? "unknown" : id.toString()));
    }
}
