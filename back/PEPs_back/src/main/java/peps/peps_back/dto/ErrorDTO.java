package peps.peps_back.dto;

import java.time.Instant;

/**
 * Data Transfer Object standardized JSON payload returned by {@code GlobalExceptionHandler} whenever
 * an HTTP request fails due to validation, authentication, authorization or server errors.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
public class ErrorDTO {

    private final String timestamp;
    private final int status;
    private final String error;
    private final String message;
    private final String path;

    public ErrorDTO(int status, String error, String message, String path) {
        this.timestamp = Instant.now().toString();
        this.status = status;
        this.error = error;
        this.message = message;
        this.path = path;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public int getStatus() {
        return status;
    }

    public String getError() {
        return error;
    }

    public String getMessage() {
        return message;
    }

    public String getPath() {
        return path;
    }
}