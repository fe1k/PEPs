package peps.peps_back.controllers;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import peps.peps_back.dto.ErrorDTO;

import javax.persistence.EntityNotFoundException;
import javax.servlet.http.HttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.lenient;

/**
 * Unit tests for {@link GlobalExceptionHandler}.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
@ExtendWith(MockitoExtension.class)
class GlobalExceptionHandlerTest {

    @Mock
    private HttpServletRequest request;

    private GlobalExceptionHandler exceptionHandler;

    @BeforeEach
    void setUp() {
        exceptionHandler = new GlobalExceptionHandler();
        lenient().when(request.getMethod()).thenReturn("GET");
        lenient().when(request.getRequestURI()).thenReturn("/api/test");
    }

    @Test
    void handleIllegalArgument_ShouldReturn400BadRequest() {
        ResponseEntity<ErrorDTO> response = exceptionHandler.handleIllegalArgument(
                new IllegalArgumentException("Volume must be between 0 and 100."), request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(400, response.getBody().getStatus());
        assertEquals("Bad Request", response.getBody().getError());
        assertEquals("Volume must be between 0 and 100.", response.getBody().getMessage());
        assertEquals("/api/test", response.getBody().getPath());
        assertNotNull(response.getBody().getTimestamp());
    }

    @Test
    void handleMalformedRequest_ShouldReturn400BadRequest() {
        MissingServletRequestParameterException ex =
                new MissingServletRequestParameterException("speciesId", "Integer");

        ResponseEntity<ErrorDTO> response = exceptionHandler.handleMalformedRequest(ex, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Malformed request payload or invalid parameter type.", response.getBody().getMessage());
    }

    @Test
    void handleInsufficientAuthentication_ShouldReturn401Unauthorized() {
        ResponseEntity<ErrorDTO> response = exceptionHandler.handleInsufficientAuthentication(
                new InsufficientAuthenticationException("Invalid credentials."), request);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(401, response.getBody().getStatus());
        assertEquals("Invalid credentials.", response.getBody().getMessage());
    }

    @Test
    void handleAccessDenied_ShouldReturn403Forbidden() {
        ResponseEntity<ErrorDTO> response = exceptionHandler.handleAccessDenied(
                new AccessDeniedException("Access denied: user is not assigned to species ID 2."), request);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(403, response.getBody().getStatus());
        assertEquals("Forbidden", response.getBody().getError());
    }

    @Test
    void handleEntityNotFound_ShouldReturn404NotFound() {
        ResponseEntity<ErrorDTO> response = exceptionHandler.handleEntityNotFound(
                new EntityNotFoundException("IoT module not found with ID: 99"), request);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(404, response.getBody().getStatus());
        assertEquals("IoT module not found with ID: 99", response.getBody().getMessage());
    }

    @Test
    void handleIllegalState_ShouldReturn409Conflict() {
        ResponseEntity<ErrorDTO> response = exceptionHandler.handleIllegalState(
                new IllegalStateException("Sound is already assigned to this playlist."), request);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(409, response.getBody().getStatus());
    }

    @Test
    void handleMaxUploadSizeExceeded_ShouldReturn413PayloadTooLarge() {
        ResponseEntity<ErrorDTO> response = exceptionHandler.handleMaxUploadSizeExceeded(
                new MaxUploadSizeExceededException(52428800L), request);

        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(413, response.getBody().getStatus());
    }

    @Test
    void handleUnexpectedException_ShouldReturn500WithoutLeakingInternalDetails() {
        RuntimeException sensitiveDbException =
                new RuntimeException("PSQLException: ERROR: relation peps.users does not exist");

        ResponseEntity<ErrorDTO> response = exceptionHandler.handleUnexpectedException(sensitiveDbException, request);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(500, response.getBody().getStatus());
        assertEquals("An unexpected internal server error occurred.", response.getBody().getMessage());
        assertFalse(response.getBody().getMessage().contains("PSQLException"));
    }
}