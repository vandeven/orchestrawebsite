package org.example.website.songs.internal.store.memory;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Typed;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.example.website.songs.api.Song;
import org.example.website.songs.api.SongFile;
import org.example.website.songs.internal.store.SongFileRepository;
import org.example.website.songs.internal.store.SongRepository;

/** Songs and file details in memory, for tests and local work. Lost when the application stops. */
@ApplicationScoped
@Typed(InMemorySongs.class)
public class InMemorySongs implements SongRepository, SongFileRepository {

    private final Map<UUID, Song> songs = new ConcurrentHashMap<>();
    private final Map<UUID, SongFile> files = new ConcurrentHashMap<>();

    @Override
    public void save(Song song) {
        songs.put(song.id(), song);
    }

    @Override
    public Optional<Song> find(UUID id) {
        return Optional.ofNullable(songs.get(id));
    }

    @Override
    public List<Song> findAll() {
        return new ArrayList<>(songs.values());
    }

    @Override
    public void delete(UUID id) {
        songs.remove(id);
    }

    @Override
    public void save(SongFile file) {
        files.put(file.id(), file);
    }

    @Override
    public Optional<SongFile> findFile(UUID id) {
        return Optional.ofNullable(files.get(id));
    }

    @Override
    public List<SongFile> findBySong(UUID songId) {
        return files.values().stream()
                .filter(file -> file.songId().equals(songId))
                .sorted(Comparator.comparing(SongFile::uploadedAt))
                .toList();
    }

    @Override
    public void deleteFile(UUID id) {
        files.remove(id);
    }

    /** For tests. */
    public void clear() {
        songs.clear();
        files.clear();
    }
}
