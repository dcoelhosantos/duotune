package br.com.duotune.instance.partytune;

import br.com.duotune.dto.RoomDtos.QueueEntry;
import br.com.duotune.model.PartyRoom;
import br.com.duotune.model.PartyRoomQueueItem;
import br.com.duotune.port.music.TrackCatalog;
import br.com.duotune.port.room.RoomStatePersistence;
import br.com.duotune.repository.PartyRoomRepository;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.springframework.transaction.annotation.Transactional;

/** Persists the shared queue and playback snapshot for PartyTune rooms. */
public class PartyTuneRoomStatePersistence implements RoomStatePersistence {
    private final PartyRoomRepository parties;

    public PartyTuneRoomStatePersistence(PartyRoomRepository parties) {
        this.parties = parties;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Snapshot> load(Long roomId) {
        return parties.findDetailedById(roomId)
                .filter(PartyRoom::isActive)
                .map(this::snapshot);
    }

    @Override
    @Transactional
    public void save(Long roomId, Snapshot snapshot) {
        PartyRoom party = parties.findDetailedById(roomId).orElse(null);
        if (party == null) return;

        if (!queue(party).equals(snapshot.queue())) {
            List<PartyRoomQueueItem> items = IntStream.range(0, snapshot.queue().size())
                    .mapToObj(position -> queueItem(party, position, snapshot.queue().get(position)))
                    .toList();
            party.replaceQueueItems(items);
        }

        party.setPlaybackState(snapshot.playing(), snapshot.positionMs(), snapshot.updatedAt(),
                snapshot.playbackRevision(), snapshot.roomVersion());
        parties.save(party);
    }

    private Snapshot snapshot(PartyRoom party) {
        return new Snapshot(queue(party), party.getRoomVersion(), party.getPlaybackRevision(),
                party.isPlaying(), party.getPositionMs(), party.getPlaybackUpdatedAtMs());
    }

    private List<QueueEntry> queue(PartyRoom party) {
        return party.getQueueItems().stream()
                .map(item -> new QueueEntry(item.getEntryId(),
                        new TrackCatalog.Track(item.getTrackId(), item.getTitle(), item.getArtist(),
                                item.getImageUrl(), item.getDurationMs()),
                        item.getAddedByUserId()))
                .toList();
    }

    private PartyRoomQueueItem queueItem(PartyRoom party, int position, QueueEntry entry) {
        TrackCatalog.Track track = entry.track();
        return new PartyRoomQueueItem(party, position, entry.id(), track.id(), track.title(),
                track.artist(), track.imageUrl(), track.durationMs(), entry.addedBy());
    }
}
