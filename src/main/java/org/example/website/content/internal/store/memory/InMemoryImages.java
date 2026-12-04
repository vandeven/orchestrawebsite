package org.example.website.content.internal.store.memory;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Typed;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.example.website.content.internal.store.ImageRecord;
import org.example.website.content.internal.store.ImageRepository;

/** The image details in memory, for tests and local work (ARC-6). */
@ApplicationScoped
@Typed(InMemoryImages.class)
public class InMemoryImages implements ImageRepository {

    private final Map<UUID, ImageRecord> images = new ConcurrentHashMap<>();

    @Override
    public void save(ImageRecord image) {
        images.put(image.id(), image);
    }

    @Override
    public Optional<ImageRecord> find(UUID id) {
        return Optional.ofNullable(images.get(id));
    }

    @Override
    public List<ImageRecord> findAll() {
        return images.values().stream()
                .sorted(Comparator.comparing(ImageRecord::uploadedAt).reversed())
                .toList();
    }

    @Override
    public void delete(UUID id) {
        images.remove(id);
    }

    /** For tests. */
    public void clear() {
        images.clear();
    }
}
