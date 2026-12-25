package cz.jpetrla.garmin.demo.activity.garmin;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GarminActivityController.class)
class GarminActivityControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GarminPersonalApiClient garminClient;

    @Test
    void searchActivities_usesDefaultsAndReturnsList() throws Exception {
        when(garminClient.searchActivities(0, 20))
                .thenReturn(List.of(new GarminActivitySummary(42L, "2026-12-01 11:00:00", new GarminActivitySummary.ActivityType("strength_training"))));

        mockMvc.perform(get("/api/garmin/activities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].activityId").value(42))
                .andExpect(jsonPath("$[0].startTimeLocal").value("2026-12-01 11:00:00"))
                .andExpect(jsonPath("$[0].activityType.typeKey").value("strength_training"));
    }

    @Test
    void searchActivities_passesStartAndLimit() throws Exception {
        when(garminClient.searchActivities(5, 10)).thenReturn(List.of());

        mockMvc.perform(get("/api/garmin/activities").param("start", "5").param("limit", "10"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(garminClient).searchActivities(5, 10);
    }

    @Test
    void searchActivities_rejectsInvalidParametersWithoutCallingGarmin() throws Exception {
        mockMvc.perform(get("/api/garmin/activities").param("start", "-1"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/garmin/activities").param("limit", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/garmin/activities").param("limit", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        verify(garminClient, never()).searchActivities(anyInt(), anyInt());
    }

    @Test
    void getActivity_returnsRawJsonUnchanged() throws Exception {
        when(garminClient.getActivity(42L)).thenReturn("{\"activityId\":42,\"averageHR\":140.0}");

        mockMvc.perform(get("/api/garmin/activities/42"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"activityId\":42,\"averageHR\":140.0}", JsonCompareMode.STRICT));
    }

    @Test
    void downloadActivityFile_returnsZipAsAttachment() throws Exception {
        byte[] zip = {1, 2, 3};
        when(garminClient.downloadActivityFile(42L)).thenReturn(zip);

        mockMvc.perform(get("/api/garmin/activities/42/file"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/zip"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"42.zip\""))
                .andExpect(content().bytes(zip));
    }

    @Test
    void garminFailure_returnsBadGatewayWithoutLeakingDetails() throws Exception {
        when(garminClient.getActivity(42L))
                .thenThrow(new GarminApiException("Authorization: Bearer secret-token failed"));

        mockMvc.perform(get("/api/garmin/activities/42"))
                .andExpect(status().isBadGateway())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("The Garmin API is currently unavailable."))
                .andExpect(content().string(not(containsString("secret-token"))));
    }

    @Test
    void garminServerError_returnsBadGateway() throws Exception {
        when(garminClient.getActivity(42L))
                .thenThrow(new GarminApiException("failed", null, HttpStatus.SERVICE_UNAVAILABLE));

        mockMvc.perform(get("/api/garmin/activities/42"))
                .andExpect(status().isBadGateway());
    }

    @Test
    void garminNotFound_returnsNotFound() throws Exception {
        when(garminClient.getActivity(42L))
                .thenThrow(new GarminApiException("failed", null, HttpStatus.NOT_FOUND));

        mockMvc.perform(get("/api/garmin/activities/42"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Garmin activity not found."));
    }

    @Test
    void garminNotConfigured_returnsServiceUnavailable() throws Exception {
        when(garminClient.getActivity(42L))
                .thenThrow(new GarminNotConfiguredException("internal configuration hint"));

        mockMvc.perform(get("/api/garmin/activities/42"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("The Garmin API key is missing or malformed."));
    }

    @Test
    void nonNumericId_returnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/garmin/activities/abc"))
                .andExpect(status().isBadRequest());
    }
}
