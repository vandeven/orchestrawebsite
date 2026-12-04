package org.example.website.songs.internal.store;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.example.website.songs.api.SongFile;

/** Storage of the details of song files (ARC-6). The files themselves are in the file storage. */
public interface SongFileRepository {

    void save(SongFile file);

    Optional<SongFile> findFile(UUID id);

    /** The files of a song, oldest upload first. */
    List<SongFile> findBySong(UUID songId);

    /**
     * The files of several songs at once, per song and oldest upload first. A song without files is
     * not in the map. One request instead of one per song.
     */
    Map<UUID, List<SongFile>> findBySongs(Collection<UUID> songIds);

    /** Not an error when the file does not exist. */
    void deleteFile(UUID id);
}
