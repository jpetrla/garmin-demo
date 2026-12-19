package cz.jpetrla.garmin.demo.activity.garmin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/garmin/activities")
@RequiredArgsConstructor
public class GarminActivityController {

    // Garmin's real maximum is unverified; this is a conservative cap.
    private static final int MAX_LIMIT = 100;

    private final GarminPersonalApiClient garminClient;

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public List<GarminActivitySummary> searchActivities(
            @RequestParam(defaultValue = "0") @Min(0) int start,
            @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_LIMIT) int limit
    ) {
        return garminClient.searchActivities(start, limit);
    }

    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public String getActivity(@PathVariable long id) {
        return garminClient.getActivity(id);
    }

    @GetMapping(value = "/{id}/file", produces = "application/zip")
    public ResponseEntity<byte[]> downloadActivityFile(@PathVariable long id) {
        byte[] zip = garminClient.downloadActivityFile(id);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(id + ".zip").build().toString())
                .body(zip);
    }
}
