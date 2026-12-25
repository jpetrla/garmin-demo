package cz.jpetrla.garmin.demo.activity.garmin;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GarminPersonalApiClientTest {

    private static final String BASE_URL = "http://garmin.test";
    private static final String TOKEN_URL = BASE_URL + "/personalapitoken-service/personal-api/personal-api-key/token";
    private static final String SEARCH_PATH = BASE_URL + "/activitylist-service/activities/search/activities";
    private static final String ACTIVITIES_JSON = """
            [{"activityId": 1, "startTimeLocal": "2026-12-01 11:00:00",
              "activityType": {"typeId": 13, "typeKey": "strength_training", "parentTypeId": 29},
              "somethingNew": true}]""";

    private MockRestServiceServer server;
    private GarminProperties properties;
    private GarminPersonalApiClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        server = MockRestServiceServer.bindTo(builder).build();

        properties = new GarminProperties();
        properties.setApiKey("test-key");

        client = new GarminPersonalApiClient(builder.build(), properties);
    }

    @Test
    void searchActivities_sendsTokenAndParametersAndIgnoresUnknownFields() {
        expectToken("jwt.token.1");
        server.expect(requestTo(SEARCH_PATH + "?start=5&limit=10"))
                .andExpect(method(org.springframework.http.HttpMethod.GET))
                .andExpect(queryParam("start", "5"))
                .andExpect(queryParam("limit", "10"))
                .andExpect(header("Authorization", "Bearer jwt.token.1"))
                .andRespond(withSuccess(ACTIVITIES_JSON, MediaType.APPLICATION_JSON));

        List<GarminActivitySummary> activities = client.searchActivities(5, 10);

        assertEquals(List.of(new GarminActivitySummary(1L, "2026-12-01 11:00:00", new GarminActivitySummary.ActivityType("strength_training"))), activities);
        server.verify();
    }

    @Test
    void token_isRequestedOnlyOnceAndReused() {
        expectToken("jwt.token.1");
        server.expect(once(), requestTo(BASE_URL + "/activity-service/activity/1"))
                .andExpect(header("Authorization", "Bearer jwt.token.1"))
                .andRespond(withSuccess("{\"activityId\":1}", MediaType.APPLICATION_JSON));
        server.expect(once(), requestTo(BASE_URL + "/activity-service/activity/2"))
                .andExpect(header("Authorization", "Bearer jwt.token.1"))
                .andRespond(withSuccess("{\"activityId\":2}", MediaType.APPLICATION_JSON));

        assertEquals("{\"activityId\":1}", client.getActivity(1L));
        assertEquals("{\"activityId\":2}", client.getActivity(2L));
        server.verify();
    }

    @Test
    void unauthorized_requestsNewTokenAndRetriesOnce() {
        expectToken("jwt.token.old");
        server.expect(once(), requestTo(BASE_URL + "/activity-service/activity/1"))
                .andExpect(header("Authorization", "Bearer jwt.token.old"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        expectToken("jwt.token.new");
        server.expect(once(), requestTo(BASE_URL + "/activity-service/activity/1"))
                .andExpect(header("Authorization", "Bearer jwt.token.new"))
                .andRespond(withSuccess("{\"activityId\":1}", MediaType.APPLICATION_JSON));

        assertEquals("{\"activityId\":1}", client.getActivity(1L));
        server.verify();
    }

    @Test
    void unauthorizedTwice_throwsGarminApiException() {
        expectToken("jwt.token.1");
        server.expect(once(), requestTo(BASE_URL + "/activity-service/activity/1"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        expectToken("jwt.token.2");
        server.expect(once(), requestTo(BASE_URL + "/activity-service/activity/1"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThrows(GarminApiException.class, () -> client.getActivity(1L));
        server.verify();
    }

    @Test
    void tokenEndpointFailure_throwsGarminApiExceptionWithoutRetryLoop() {
        server.expect(once(), requestTo(TOKEN_URL))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThrows(GarminApiException.class, () -> client.getActivity(1L));
        server.verify();
    }

    @Test
    void emptyTokenResponse_throwsGarminApiException() {
        server.expect(once(), requestTo(TOKEN_URL))
                .andRespond(withSuccess("  ", MediaType.TEXT_PLAIN));

        assertThrows(GarminApiException.class, () -> client.getActivity(1L));
        server.verify();
    }

    @Test
    void nonJwtTokenResponse_isRejectedAndNotCached() {
        server.expect(once(), requestTo(TOKEN_URL))
                .andRespond(withSuccess("<html>\n<body>Maintenance</body>\n</html>", MediaType.TEXT_HTML));
        expectToken("jwt.token.1");
        server.expect(once(), requestTo(BASE_URL + "/activity-service/activity/1"))
                .andExpect(header("Authorization", "Bearer jwt.token.1"))
                .andRespond(withSuccess("{\"activityId\":1}", MediaType.APPLICATION_JSON));

        assertThrows(GarminApiException.class, () -> client.getActivity(1L));
        assertEquals("{\"activityId\":1}", client.getActivity(1L));
        server.verify();
    }

    @Test
    void searchActivities_returnsEmptyListForEmptyBody() {
        expectToken("jwt.token.1");
        server.expect(once(), requestTo(SEARCH_PATH + "?start=0&limit=20"))
                .andRespond(withSuccess());

        assertEquals(List.of(), client.searchActivities(0, 20));
    }

    @Test
    void missingTokenBody_throwsGarminApiException() {
        server.expect(once(), requestTo(TOKEN_URL))
                .andRespond(withSuccess());

        assertThrows(GarminApiException.class, () -> client.getActivity(1L));
    }

    @Test
    void ioError_isWrappedInGarminApiExceptionWithoutStatus() {
        expectToken("jwt.token.1");
        server.expect(once(), requestTo(BASE_URL + "/activity-service/activity/1"))
                .andRespond(withException(new IOException("connection reset")));

        GarminApiException ex = assertThrows(GarminApiException.class, () -> client.getActivity(1L));

        assertNull(ex.getStatus());
    }

    @Test
    void serverError_isWrappedInGarminApiException() {
        expectToken("jwt.token.1");
        server.expect(once(), requestTo(BASE_URL + "/activity-service/activity/1"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThrows(GarminApiException.class, () -> client.getActivity(1L));
        server.verify();
    }

    @Test
    void downloadActivityFile_returnsBytes() {
        byte[] zip = {1, 2, 3};
        expectToken("jwt.token.1");
        server.expect(once(), requestTo(BASE_URL + "/download-service/files/activity/7"))
                .andExpect(header("Authorization", "Bearer jwt.token.1"))
                .andRespond(withSuccess(zip, MediaType.APPLICATION_OCTET_STREAM));

        assertArrayEquals(zip, client.downloadActivityFile(7L));
        server.verify();
    }

    @Test
    void downloadActivityFile_emptyResponseThrowsGarminApiException() {
        expectToken("jwt.token.1");
        server.expect(once(), requestTo(BASE_URL + "/download-service/files/activity/7"))
                .andRespond(withSuccess(new byte[0], MediaType.APPLICATION_OCTET_STREAM));

        assertThrows(GarminApiException.class, () -> client.downloadActivityFile(7L));
        server.verify();
    }

    @Test
    void notFound_carriesHttpStatusInException() {
        expectToken("jwt.token.1");
        server.expect(once(), requestTo(BASE_URL + "/activity-service/activity/1"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        GarminApiException ex = assertThrows(GarminApiException.class, () -> client.getActivity(1L));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void missingApiKey_failsWithoutAnyHttpCall() {
        properties.setApiKey("");

        assertThrows(GarminNotConfiguredException.class, () -> client.getActivity(1L));
        server.verify();   // no expectations were set, so any request would have failed the call
    }

    private void expectToken(String token) {
        server.expect(once(), requestTo(TOKEN_URL))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andExpect(header("Authorization", "ApiKey test-key"))
                .andRespond(withSuccess(token + "\n", MediaType.TEXT_PLAIN));
    }
}
