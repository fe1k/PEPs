package peps.peps_back.controllers;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import peps.peps_back.dto.ErrorDTO;

import javax.persistence.EntityNotFoundException;
import javax.servlet.http.HttpServletRequest;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

/**
 * Global REST exception handler translating service, security and Spring MVC exceptions
 * into consistent HTTP status codes and {@link ErrorDTO} JSON payloads.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // 400 bad request
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorDTO> handleIllegalArgument(
            IllegalArgumentException ex, HttpServletRequest request) {
        LOGGER.warn("Bad request on [{} {}]: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        return buildResponse(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
    }

    // 400 bad request
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorDTO> handleValidationErrors(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        String details = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));
        if (details.isBlank()) {
            details = "Request payload validation failed.";
        }
        LOGGER.warn("Validation failure on [{} {}]: {}", request.getMethod(), request.getRequestURI(), details);
        return buildResponse(HttpStatus.BAD_REQUEST, details, request);
    }

    // 400 bad request
    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ErrorDTO> handleMalformedRequest(
            Exception ex, HttpServletRequest request) {
        LOGGER.warn("Malformed request on [{} {}]: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        return buildResponse(
                HttpStatus.BAD_REQUEST,
                "Malformed request payload or invalid parameter type.",
                request
        );
    }

    // 401 unauthorized
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorDTO> handleAuthenticationException(
            AuthenticationException ex, HttpServletRequest request) {
        LOGGER.warn("Authentication failure on [{} {}]: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        return buildResponse(HttpStatus.UNAUTHORIZED, ex.getMessage(), request);
    }

    // 403 forbidden
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorDTO> handleAccessDenied(
            AccessDeniedException ex, HttpServletRequest request) {
        LOGGER.warn("Authorization denied on [{} {}]: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        return buildResponse(HttpStatus.FORBIDDEN, ex.getMessage(), request);
    }

    // 404 not found
    @ExceptionHandler({EntityNotFoundException.class, NoSuchElementException.class})
    public ResponseEntity<ErrorDTO> handleEntityNotFound(
            RuntimeException ex, HttpServletRequest request) {
        LOGGER.warn("Resource not found on [{} {}]: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        return buildResponse(HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    // 409 conflict
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorDTO> handleIllegalState(
            IllegalStateException ex, HttpServletRequest request) {
        LOGGER.warn("State conflict on [{} {}]: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        return buildResponse(HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    // 413 payload too large
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorDTO> handleMaxUploadSizeExceeded(
            MaxUploadSizeExceededException ex, HttpServletRequest request) {
        LOGGER.warn("Upload size limit exceeded on [{} {}]", request.getMethod(), request.getRequestURI());
        return buildResponse(
                HttpStatus.PAYLOAD_TOO_LARGE,
                "Uploaded audio file exceeds the maximum allowed size (50 MB).",
                request
        );
    }

    // 500 internal server error
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorDTO> handleUnexpectedException(
            Exception ex, HttpServletRequest request) {
        LOGGER.error("Unhandled internal server error on [{} {}]", request.getMethod(), request.getRequestURI(), ex);
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected internal server error occurred.",
                request
        );
    }

    private ResponseEntity<ErrorDTO> buildResponse(
            HttpStatus status, String message, HttpServletRequest request) {
        String path = (request != null && request.getRequestURI() != null) ? request.getRequestURI() : "";
        String safeMessage = (message != null && !message.isBlank()) ? message : status.getReasonPhrase();
        ErrorDTO body = new ErrorDTO(status.value(), status.getReasonPhrase(), safeMessage, path);
        return ResponseEntity.status(status).body(body);
    }
}