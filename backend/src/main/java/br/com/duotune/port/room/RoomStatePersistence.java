package br.com.duotune.port.room;

import br.com.duotune.dto.RoomDtos.QueueEntry;
import br.com.duotune.port.music.TrackCatalog;
import java.util.List;
import java.util.Optional;

/** Armazena a fila, histórico de faixas tocadas e snapshot do playback sem amarrar o núcleo da sala ao database. */
public interface RoomStatePersistence {
    Optional<Snapshot> load(Long roomId);

    void save(Long roomId, Snapshot snapshot);

    record Snapshot(List<QueueEntry> queue, List<TrackCatalog.Track> playedTracks,
                    long playbackRevision, boolean playing, long positionMs, long updatedAt) {
        public Snapshot {
            queue = List.copyOf(queue);
            playedTracks = playedTracks == null ? List.of() : List.copyOf(playedTracks);
        }

        public Snapshot(List<QueueEntry> queue, long playbackRevision,
                        boolean playing, long positionMs, long updatedAt) {
            this(queue, List.of(), playbackRevision, playing, positionMs, updatedAt);
        }
    }
}
