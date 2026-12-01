package cz.jpetrla.garmin.demo.activity.garmin;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Getter
@Setter
@ToString
@ConfigurationProperties("garmin")
public class GarminProperties {

    private String baseUrl = "https://personal.connectapi.garmin.com";

    @ToString.Exclude
    private String apiKey = "";

    private Duration timeout = Duration.ofSeconds(30);

    private int initialLookbackDays = 30;
    private int overlapDays = 1;
    private int pageSize = 20;

    @PostConstruct
    void validate() {
        if (timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("garmin.timeout must be positive");
        }

        if (initialLookbackDays < 1) {
            throw new IllegalArgumentException("garmin.initial-lookback-days must be >= 1");
        }

        if (overlapDays < 0) {
            throw new IllegalArgumentException("garmin.overlap-days must be >= 0");
        }

        if (pageSize < 1 || pageSize > 100) {
            throw new IllegalArgumentException("garmin.page-size must be between 1 and 100");
        }
    }

    /** Called when the key is actually needed, so the app can start without it. */
    public String requireApiKey() {
        String key = apiKey.strip();

        if (key.isEmpty()) {
            throw new IllegalStateException("Garmin API key is not configured (set GARMIN_PERSONAL_API_KEY).");
        }

        // Printable ASCII only: typographic quotes or stray characters make Garmin answer with
        // an unhelpful 400 "Authentication missing".
        if (!key.chars().allMatch(c -> c >= 0x21 && c <= 0x7E)) {
            throw new IllegalStateException("Garmin API key contains characters outside printable ASCII.");
        }
        
        return key;
    }
}
