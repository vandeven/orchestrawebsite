package org.example.website;

import io.smallrye.config.ConfigValidationException;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;
import io.smallrye.config.validator.BeanValidationConfigValidatorImpl;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Checks settings against the annotations of one config mapping, the same way Quarkus does when the
 * application starts (ARC-11), without starting the application.
 */
public final class ConfigCheck {

    private ConfigCheck() {}

    /**
     * The problems Quarkus would report, each as "property message", or an empty list when the
     * settings are valid.
     */
    public static List<String> problems(Class<?> mapping, Map<String, String> settings) {
        try {
            new SmallRyeConfigBuilder()
                    .withMapping(mapping)
                    .withSources(new PropertiesConfigSource(settings, "test", 500))
                    .withValidator(new BeanValidationConfigValidatorImpl())
                    .build();
            return List.of();
        } catch (ConfigValidationException e) {
            List<String> problems = new ArrayList<>();
            for (int i = 0; i < e.getProblemCount(); i++) {
                problems.add(e.getProblem(i).getMessage());
            }
            return problems;
        }
    }

    /** The settings with one value changed, or removed when it is null. */
    public static Map<String, String> with(Map<String, String> settings, String key, String value) {
        Map<String, String> changed = new HashMap<>(settings);
        if (value == null) {
            changed.remove(key);
        } else {
            changed.put(key, value);
        }
        return changed;
    }
}
