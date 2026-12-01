package cz.jpetrla.garmin.demo.activity.api;

import cz.jpetrla.garmin.demo.activity.ActivityService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ActivityController.class)
class ActivityControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ActivityService activityService;

    @Test
    void getActivities_usesStableDefaultPagination() throws Exception {
        when(activityService.getActivities(any(Pageable.class))).thenReturn(Page.empty());

        mockMvc.perform(get("/api/activities"))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(activityService).getActivities(pageableCaptor.capture());

        Pageable pageable = pageableCaptor.getValue();
        assertEquals(0, pageable.getPageNumber());
        assertEquals(20, pageable.getPageSize());
        assertEquals(Sort.by(
                Sort.Order.desc("startedAt"),
                Sort.Order.desc("id")
        ), pageable.getSort());
    }

    @Test
    void upload_rejectsEmptyFileWithoutCallingService() throws Exception {
        MockMultipartFile empty = new MockMultipartFile(
                "file", "activity.fit", "application/octet-stream", new byte[0]);

        mockMvc.perform(multipart("/api/activities/upload").file(empty))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("File is empty."));

        verify(activityService, never()).importFit(any());
    }

    @Test
    void upload_rejectsNonFitExtensionWithoutCallingService() throws Exception {
        MockMultipartFile wrongExtension = new MockMultipartFile(
                "file", "activity.txt", "text/plain", new byte[]{1});

        mockMvc.perform(multipart("/api/activities/upload").file(wrongExtension))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Only .fit files are supported."));

        verify(activityService, never()).importFit(any());
    }

    @Test
    void upload_passesFileBytesToServiceAndReturnsCreated() throws Exception {
        byte[] content = {1, 2, 3};
        MockMultipartFile file = new MockMultipartFile(
                "file", "activity.fit", "application/octet-stream", content);
        ActivityResponse response = new ActivityResponse(42L, "RUNNING", null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null);
        when(activityService.importFit(any())).thenReturn(response);

        mockMvc.perform(multipart("/api/activities/upload").file(file))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/activities/42"))
                .andExpect(jsonPath("$.id").value(42));

        verify(activityService).importFit(content);
    }

    @Test
    void upload_returnsGenericServerErrorWhenFileCannotBeRead() throws Exception {
        MockMultipartFile unreadable = spy(new MockMultipartFile(
                "file", "activity.fit", "application/octet-stream", new byte[]{1}));
        doThrow(new IOException("disk error")).when(unreadable).getBytes();

        mockMvc.perform(multipart("/api/activities/upload").file(unreadable))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred. Please try again later."));

        verify(activityService, never()).importFit(any());
    }
}
