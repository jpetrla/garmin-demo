package cz.jpetrla.garmin.demo.activity.garmin;

import org.springframework.http.HttpStatusCode;

public class GarminApiException extends RuntimeException {

    /** HTTP status returned by Garmin, or {@code null} when there was no HTTP response (I/O error, empty body). */
    private final HttpStatusCode status;

    public GarminApiException(String message) {
        this(message, null, null);
    }

    public GarminApiException(String message, Throwable cause) {
        this(message, cause, null);
    }

    public GarminApiException(String message, Throwable cause, HttpStatusCode status) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatusCode getStatus() {
        return status;
    }
}
