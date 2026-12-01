package cz.jpetrla.garmin.demo.activity.garmin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.NestedExceptionUtils;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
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
            assertEquals("", properties.getApiKey());
            assertEquals(Duration.ofSeconds(30), properties.getTimeout());
            assertEquals(30, properties.getInitialLookbackDays());
            assertEquals(1, properties.getOverlapDays());
            assertEquals(20, properties.getPageSize());
        });
    }

    @Test
    void bindsConfiguredValues() {
        contextRunner
                .withPropertyValues(
                        "garmin.api-key=abc123",
                        "garmin.base-url=http://localhost:1",
                        "garmin.timeout=5s",
                        "garmin.initial-lookback-days=7",
                        "garmin.overlap-days=2",
                        "garmin.page-size=50")
                .run(context -> {
                    GarminProperties properties = context.getBean(GarminProperties.class);

                    assertEquals("abc123", properties.getApiKey());
                    assertEquals("http://localhost:1", properties.getBaseUrl());
                    assertEquals(Duration.ofSeconds(5), properties.getTimeout());
                    assertEquals(7, properties.getInitialLookbackDays());
                    assertEquals(2, properties.getOverlapDays());
                    assertEquals(50, properties.getPageSize());
                });
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "garmin.timeout=0s              | garmin.timeout must be positive",
            "garmin.timeout=-1s             | garmin.timeout must be positive",
            "garmin.initial-lookback-days=0 | garmin.initial-lookback-days must be >= 1",
            "garmin.overlap-days=-1         | garmin.overlap-days must be >= 0",
            "garmin.page-size=0             | garmin.page-size must be between 1 and 100",
            "garmin.page-size=101           | garmin.page-size must be between 1 and 100"
    })
    void failsStartupOnInvalidValue(String property, String expectedMessage) {
        contextRunner
                .withPropertyValues(property)
                .run(context -> {
                    Throwable failure = context.getStartupFailure();

                    assertNotNull(failure);
                    Throwable rootCause = NestedExceptionUtils.getMostSpecificCause(failure);
                    assertInstanceOf(IllegalArgumentException.class, rootCause);
                    assertEquals(expectedMessage, rootCause.getMessage());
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

        IllegalStateException exception = assertThrows(IllegalStateException.class, properties::requireApiKey);

        assertTrue(exception.getMessage().contains("not configured"));
    }

    @Test
    void requireApiKey_rejectsBlankKey() {
        GarminProperties properties = new GarminProperties();
        properties.setApiKey("   ");

        assertThrows(IllegalStateException.class, properties::requireApiKey);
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

        IllegalStateException exception = assertThrows(IllegalStateException.class, properties::requireApiKey);

        assertTrue(exception.getMessage().contains("printable ASCII"));
        assertFalse(exception.getMessage().contains(key));
    }
}
