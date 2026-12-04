package org.example.website.content.internal.store.memory;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Typed;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.example.website.content.api.texts.EditableText;
import org.example.website.content.api.texts.TextKey;
import org.example.website.content.internal.store.TextRepository;

/**
 * The texts in memory, lost when the application stops. Only used with {@code STORAGE=memory}:
 * tests, development and the container smoke test, never a real deployment.
 */
@ApplicationScoped
@Typed(InMemoryTexts.class)
public class InMemoryTexts implements TextRepository {

    private final Map<TextKey, EditableText> texts = new ConcurrentHashMap<>();

    @Override
    public Optional<EditableText> find(TextKey key) {
        return Optional.ofNullable(texts.get(key));
    }

    @Override
    public Map<TextKey, EditableText> findAll(Collection<TextKey> keys) {
        Map<TextKey, EditableText> found = new EnumMap<>(TextKey.class);
        keys.stream().filter(texts::containsKey).forEach(key -> found.put(key, texts.get(key)));
        return found;
    }

    @Override
    public void save(EditableText text) {
        texts.put(text.key(), text);
    }
}
