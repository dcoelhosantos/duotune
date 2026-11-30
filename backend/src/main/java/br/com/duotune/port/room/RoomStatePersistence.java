package br.com.duotune.port.room;

import br.com.duotune.dto.RoomDtos.QueueEntry;
import java.util.List;
import java.util.Optional;

/** Armazena a fila e snapshot do playback sem amarrar o núcleo da sala ao database. */
public interface RoomStatePersistence {
    Optional<Snapshot> load(Long roomId);

    void save(Long roomId, Snapshot snapshot);

    record Snapshot(List<QueueEntry> queue, long roomVersion, long playbackRevision,
                    boolean playing, long positionMs, long updatedAt) {
        public Snapshot {
            queue = List.copyOf(queue);
        }
    }
}
