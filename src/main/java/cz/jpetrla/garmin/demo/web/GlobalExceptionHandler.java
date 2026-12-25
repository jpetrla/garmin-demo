package cz.jpetrla.garmin.demo.web;

import cz.jpetrla.garmin.demo.activity.ActivityNotFoundException;
import cz.jpetrla.garmin.demo.activity.DuplicateActivityException;
import cz.jpetrla.garmin.demo.activity.InvalidActivityFileException;
import cz.jpetrla.garmin.demo.activity.garmin.GarminApiException;
import cz.jpetrla.garmin.demo.activity.garmin.GarminNotConfiguredException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String GENERIC_ERROR_MESSAGE = "An unexpected error occurred. Please try again later.";

    @ExceptionHandler(InvalidActivityFileException.class)
    public ProblemDetail handleInvalidActivityFile(InvalidActivityFileException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(PropertyReferenceException.class)
    public ProblemDetail handleUnknownSortProperty(PropertyReferenceException ex) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Unknown sort property: " + ex.getPropertyName());
    }

    @ExceptionHandler(ActivityNotFoundException.class)
    public ProblemDetail handleActivityNotFound(ActivityNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(DuplicateActivityException.class)
    public ProblemDetail handleDuplicateActivity(DuplicateActivityException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(GarminApiException.class)
    public ProblemDetail handleGarminApiException(GarminApiException ex) {
        if (ex.getStatus() != null && ex.getStatus().isSameCodeAs(HttpStatus.NOT_FOUND)) {
            return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Garmin activity not found.");
        }

        log.error("Garmin API call failed", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "The Garmin API is currently unavailable.");
    }

    @ExceptionHandler(GarminNotConfiguredException.class)
    public ProblemDetail handleGarminNotConfigured(GarminNotConfiguredException ex) {
        log.warn("Garmin API is not configured: {}", ex.getMessage());
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "The Garmin API key is missing or malformed.");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpectedException(Exception ex) {
        log.error("Unhandled exception while processing request", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, GENERIC_ERROR_MESSAGE);
    }
}
