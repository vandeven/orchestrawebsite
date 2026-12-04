package org.example.website.platform;

import static org.example.website.ConfigCheck.problems;
import static org.example.website.ConfigCheck.with;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Map;
import org.example.website.platform.api.PlatformConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The platform settings that are checked by their annotations (ARC-11): valid, boundary and invalid
 * input. The base address depends on the launch mode and is tested in {@code ConfigRulesTest}.
 */
class PlatformConfigTest {

    private static final Map<String, String> VALID =
            Map.of(
                    "website.name", "Name",
                    "website.public-base-url", "https://example.org",
                    "website.image-origin", "https://storage.googleapis.com/images/",
                    "website.file-origin", "https://storage.googleapis.com/files/");

    private static List<String> check(String key, String value) {
        return problems(PlatformConfig.class, with(VALID, key, value));
    }

    @Test
    void validSettingsHaveNoProblems() {
        assertEquals(List.of(), problems(PlatformConfig.class, VALID));
    }

    @Test
    void nameLengthBoundary() {
        assertEquals(List.of(), check("website.name", "a"));
        assertEquals(List.of(), check("website.name", "a".repeat(100)));
        assertEquals(1, check("website.name", "a".repeat(101)).size());
        assertEquals(1, check("website.name", "   ").size());
        assertEquals(1, check("website.name", null).size(), "the name is required");
    }

    @ParameterizedTest
    @ValueSource(strings = {"DEBUG", "INFO", "WARNING", "ERROR", "debug", "Info", " warning "})
    void acceptsTheFourLogLevelsInAnyCase(String level) {
        assertEquals(List.of(), check("website.log-level", level));
    }

    @ParameterizedTest
    @ValueSource(strings = {"TRACE", "WARN", "FATAL", "OFF", "ALL", "verbose", "INFO;rm", " "})
    void refusesOtherLogLevels(String level) {
        assertEquals(1, check("website.log-level", level).size());
    }

    @Test
    void proxyHopsBoundary() {
        for (String hops : new String[] {"0", "1", "2"}) {
            assertEquals(List.of(), check("website.client-ip-proxy-hops", hops));
        }
        assertEquals(1, check("website.client-ip-proxy-hops", "-1").size());
        assertEquals(1, check("website.client-ip-proxy-hops", "3").size());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "https://storage.googleapis.com/my-bucket/",
                "https://images.example.org/",
                "https://a.b:8443/x/y/"
            })
    void acceptsPlainHttpsOriginsWithATrailingSlash(String origin) {
        assertEquals(List.of(), check("website.image-origin", origin));
        assertEquals(List.of(), check("website.file-origin", origin));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "http://images.example.org/",
                "https://images.example.org",
                "https://x.example/; script-src *",
                "https://x.example/ img-src *",
                "https://x.example/\r\nSet-Cookie: a=b",
                "*",
                "https://*.example.org/",
                "https:///",
                "https://x.example//"
            })
    void refusesOriginsThatCouldChangeThePolicy(String origin) {
        assertEquals(1, check("website.image-origin", origin).size(), origin);
        assertEquals(1, check("website.file-origin", origin).size(), origin);
    }

    @Test
    void originLengthBoundary() {
        String atLimit = "https://" + "a".repeat(200 - 9) + "/";
        assertEquals(200, atLimit.length());
        assertEquals(List.of(), check("website.image-origin", atLimit));
        assertEquals(1, check("website.image-origin", "https://a" + atLimit.substring(8)).size());
    }

    @Test
    void reportsEveryProblemWithoutShowingValues() {
        Map<String, String> settings = with(VALID, "website.name", "   ");
        settings = with(settings, "website.log-level", "LOUD");
        settings = with(settings, "website.image-origin", "https://secret-host.example");
        List<String> found = problems(PlatformConfig.class, settings);
        assertEquals(3, found.size());
        found.forEach(p -> {
            assertFalse(p.contains("secret-host"));
            assertFalse(p.contains("LOUD"));
        });
    }
}
