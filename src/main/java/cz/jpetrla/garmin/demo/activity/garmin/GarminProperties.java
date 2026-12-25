package cz.jpetrla.garmin.demo.activity.garmin;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Getter
@Setter
@ToString
@Validated
@ConfigurationProperties("garmin")
public class GarminProperties {

    private String baseUrl = "https://personal.connectapi.garmin.com";

    @Getter(AccessLevel.NONE)   // read only through requireApiKey()
    @ToString.Exclude
    private String apiKey = "";

    @DurationMin(nanos = 1)   // must be positive
    private Duration timeout = Duration.ofSeconds(30);

    /** Called when the key is actually needed, so the app can start without it. */
    public String requireApiKey() {
        String key = apiKey.strip();

        if (key.isEmpty()) {
            throw new GarminNotConfiguredException("Garmin API key is not configured (set GARMIN_PERSONAL_API_KEY).");
        }

        // Printable ASCII only: typographic quotes or stray characters make Garmin answer with
        // an unhelpful 400 "Authentication missing".
        if (!key.chars().allMatch(c -> c >= 0x21 && c <= 0x7E)) {
            throw new GarminNotConfiguredException("Garmin API key contains characters outside printable ASCII.");
        }
        
        return key;
    }
}
