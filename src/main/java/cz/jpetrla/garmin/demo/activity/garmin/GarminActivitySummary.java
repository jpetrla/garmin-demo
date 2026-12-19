package cz.jpetrla.garmin.demo.activity.garmin;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GarminActivitySummary(
        long activityId,
        String startTimeLocal,
        ActivityType activityType
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ActivityType(String typeKey) {
    }
}
