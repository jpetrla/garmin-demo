package cz.jpetrla.garmin.demo.activity.garmin;

import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.function.Function;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class GarminPersonalApiClient {

    private static final String TOKEN_PATH = "/personalapitoken-service/personal-api/personal-api-key/token";
    private static final String SEARCH_PATH = "/activitylist-service/activities/search/activities";
    private static final String ACTIVITY_PATH = "/activity-service/activity/{id}";
    private static final String DOWNLOAD_PATH = "/download-service/files/activity/{id}";

    // Base64url parts separated by dots: three for a signed JWT, five for an encrypted one.
    private static final Pattern JWT = Pattern.compile("[A-Za-z0-9_-]+(\\.[A-Za-z0-9_-]+){2,4}");

    private final RestClient restClient;
    private final GarminProperties properties;

    private String accessToken;

    public List<GarminActivitySummary> searchActivities(int start, int limit) {
        List<GarminActivitySummary> activities = call(token -> restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(SEARCH_PATH)
                        .queryParam("start", start)
                        .queryParam("limit", limit)
                        .build())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                }));

        return activities == null ? List.of() : activities;
    }

    public String getActivity(long activityId) {
        return call(token -> restClient.get()
                .uri(ACTIVITY_PATH, activityId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(String.class));
    }

    public byte[] downloadActivityFile(long activityId) {
        byte[] file = call(token -> restClient.get()
                .uri(DOWNLOAD_PATH, activityId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .body(byte[].class));

        if (file == null) {
            throw new GarminApiException("Garmin returned an empty file for activity " + activityId);
        }

        return file;
    }

    private <T> T call(Function<String, T> request) {
        try {
            try {
                return request.apply(token());
            } catch (HttpClientErrorException.Unauthorized e) {
                forgetToken();
                return request.apply(token());   // a second 401 is a real failure
            }
        } catch (RestClientResponseException e) {
            throw new GarminApiException("Garmin API call failed with status " + e.getStatusCode(), e, e.getStatusCode());
        } catch (RestClientException e) {
            throw new GarminApiException("Garmin API call failed", e);
        }
    }

    private synchronized String token() {
        if (accessToken == null) {
            accessToken = requestToken();
        }

        return accessToken;
    }

    private synchronized void forgetToken() {
        accessToken = null;
    }

    private String requestToken() {
        String token;

        try {
            token = restClient.post()
                    .uri(TOKEN_PATH)
                    .header(HttpHeaders.AUTHORIZATION, "ApiKey " + properties.requireApiKey())
                    .accept(MediaType.ALL)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException e) {
            throw new GarminApiException("Failed to obtain Garmin access token", e);
        }

        if (token == null || token.isBlank()) {
            throw new GarminApiException("Garmin token endpoint returned an empty response");
        }

        // The token is cached until Garmin answers 401, so anything else (e.g. an HTML maintenance
        // page sent with status 200) must be rejected here. The body is left out of the message,
        // because it may contain a credential.
        String stripped = token.strip();
        if (!JWT.matcher(stripped).matches()) {
            throw new GarminApiException("Garmin token endpoint returned something other than a JWT");
        }

        return stripped;
    }
}
