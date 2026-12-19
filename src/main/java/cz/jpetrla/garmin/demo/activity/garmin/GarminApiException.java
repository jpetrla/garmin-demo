package cz.jpetrla.garmin.demo.activity.garmin;

import lombok.Getter;
import org.springframework.http.HttpStatusCode;

@Getter
public class GarminApiException extends RuntimeException {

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
}
