package cz.jpetrla.garmin.demo.activity.garmin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.NestedExceptionUtils;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GarminPropertiesTest {

    private final ApplicationContextRunner contextRunner =
            new ApplicationContextRunner().withUserConfiguration(GarminConfig.class);

    @Test
    void usesDefaultsWhenNothingIsConfigured() {
        contextRunner.run(context -> {
            GarminProperties properties = context.getBean(GarminProperties.class);

            assertEquals("https://personal.connectapi.garmin.com", properties.getBaseUrl());
            assertThrows(GarminNotConfiguredException.class, properties::requireApiKey);
            assertEquals(Duration.ofSeconds(30), properties.getTimeout());
        });
    }

    @Test
    void bindsConfiguredValues() {
        contextRunner
                .withPropertyValues(
                        "garmin.api-key=abc123",
                        "garmin.base-url=http://localhost:1",
                        "garmin.timeout=5s")
                .run(context -> {
                    GarminProperties properties = context.getBean(GarminProperties.class);

                    assertEquals("abc123", properties.requireApiKey());
                    assertEquals("http://localhost:1", properties.getBaseUrl());
                    assertEquals(Duration.ofSeconds(5), properties.getTimeout());
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"0s", "-1s"})
    void failsStartupOnNonPositiveTimeout(String timeout) {
        contextRunner
                .withPropertyValues("garmin.timeout=" + timeout)
                .run(context -> {
                    Throwable failure = context.getStartupFailure();

                    assertNotNull(failure);
                    assertTrue(NestedExceptionUtils.getMostSpecificCause(failure).getMessage().contains("garmin.timeout"));
                });
    }

    @Test
    void toStringDoesNotExposeApiKey() {
        contextRunner
                .withPropertyValues("garmin.api-key=super-secret-key", "garmin.base-url=http://localhost:1")
                .run(context -> {
                    String text = context.getBean(GarminProperties.class).toString();

                    assertFalse(text.contains("super-secret-key"));
                    assertTrue(text.contains("http://localhost:1"));
                });
    }

    @Test
    void requireApiKey_returnsTrimmedKey() {
        GarminProperties properties = new GarminProperties();
        properties.setApiKey("  abc123  ");

        assertEquals("abc123", properties.requireApiKey());
    }

    @Test
    void requireApiKey_rejectsMissingKey() {
        GarminProperties properties = new GarminProperties();

        GarminNotConfiguredException exception = assertThrows(GarminNotConfiguredException.class, properties::requireApiKey);

        assertTrue(exception.getMessage().contains("not configured"));
    }

    @Test
    void requireApiKey_rejectsBlankKey() {
        GarminProperties properties = new GarminProperties();
        properties.setApiKey("   ");

        assertThrows(GarminNotConfiguredException.class, properties::requireApiKey);
    }

    @ParameterizedTest
    @CsvSource({
            "’abc123’",   // typographic quotes copied together with the key
            "abc 123",              // whitespace inside the key
            "klíč123"     // non-ASCII letters
    })
    void requireApiKey_rejectsCharactersOutsidePrintableAscii(String key) {
        GarminProperties properties = new GarminProperties();
        properties.setApiKey(key);

        GarminNotConfiguredException exception = assertThrows(GarminNotConfiguredException.class, properties::requireApiKey);

        assertTrue(exception.getMessage().contains("printable ASCII"));
        assertFalse(exception.getMessage().contains(key));
    }
}
