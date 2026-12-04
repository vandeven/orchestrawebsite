package org.example.website.content.internal.store;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import org.example.website.content.api.texts.EditableText;
import org.example.website.content.api.texts.TextKey;

/** Storage of the editable texts. No history is kept: saving replaces the text (EDT). */
public interface TextRepository {

    Optional<EditableText> find(TextKey key);

    /** Several texts in one request. A text that was never saved is not in the map. */
    Map<TextKey, EditableText> findAll(Collection<TextKey> keys);

    void save(EditableText text);
}
