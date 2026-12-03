package br.com.duotune.instance.partytune;

import br.com.duotune.dto.RoomDtos.QueueEntry;
import br.com.duotune.model.PartyRoom;
import br.com.duotune.model.PartyRoomPlayedTrack;
import br.com.duotune.model.PartyRoomQueueItem;
import br.com.duotune.port.music.TrackCatalog;
import br.com.duotune.port.room.RoomStatePersistence;
import br.com.duotune.repository.PartyRoomPlayedTrackRepository;
import br.com.duotune.repository.PartyRoomRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import org.springframework.transaction.annotation.Transactional;

/** Persiste a fila compartilhada, histórico de faixas tocadas e snapshot de reprodução para salas PartyTune. */
public class PartyTuneRoomStatePersistence implements RoomStatePersistence {
    private final PartyRoomRepository parties;
    private final PartyRoomPlayedTrackRepository playedTracks;
    private final Map<Long, Integer> persistedPlayedCounts = new ConcurrentHashMap<>();

    public PartyTuneRoomStatePersistence(PartyRoomRepository parties,
            PartyRoomPlayedTrackRepository playedTracks) {
        this.parties = parties;
        this.playedTracks = playedTracks;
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

        List<QueueEntry> existingQueue = queue(party);
        if (!existingQueue.equals(snapshot.queue())) {
            if (isAppendOnly(existingQueue, snapshot.queue())) {
                for (int position = existingQueue.size(); position < snapshot.queue().size(); position++) {
                    party.appendQueueItem(queueItem(party, position, snapshot.queue().get(position)));
                }
            } else {
                List<PartyRoomQueueItem> items = IntStream.range(0, snapshot.queue().size())
                        .mapToObj(position -> queueItem(party, position, snapshot.queue().get(position)))
                        .toList();
                party.replaceQueueItems(items);
            }
        }

        party.setPlaybackState(snapshot.playing(), snapshot.positionMs(), snapshot.updatedAt(),
                snapshot.playbackRevision());
        parties.save(party);

        saveNewPlayedTracks(party, snapshot.playedTracks());
        if (!party.isActive()) {
            persistedPlayedCounts.remove(party.getId());
        }
    }

    private boolean isAppendOnly(List<QueueEntry> existing, List<QueueEntry> updated) {
        if (updated.size() <= existing.size()) return false;
        for (int index = 0; index < existing.size(); index++) {
            if (!existing.get(index).equals(updated.get(index))) {
                return false;
            }
        }
        return true;
    }

    private void saveNewPlayedTracks(PartyRoom party, List<TrackCatalog.Track> snapshotPlayedTracks) {
        if (snapshotPlayedTracks == null || snapshotPlayedTracks.isEmpty()) return;
        Integer knownCount = persistedPlayedCounts.get(party.getId());
        if (knownCount != null && knownCount >= snapshotPlayedTracks.size()) {
            return;
        }

        List<PartyRoomPlayedTrack> existing = playedTracks.findAllByPartyRoom_IdOrderByPositionAsc(party.getId());
        Set<String> savedIds = new HashSet<>();
        int nextPosition = existing.size();
        for (PartyRoomPlayedTrack item : existing) {
            savedIds.add(item.getTrackId());
            if (item.getPosition() >= nextPosition) {
                nextPosition = item.getPosition() + 1;
            }
        }

        List<PartyRoomPlayedTrack> toInsert = new ArrayList<>();
        for (TrackCatalog.Track track : snapshotPlayedTracks) {
            if (track == null || track.id() == null || track.id().isBlank()) continue;
            if (savedIds.add(track.id())) {
                toInsert.add(new PartyRoomPlayedTrack(party, nextPosition++, track.id(),
                        track.title(), track.artist(), track.imageUrl(), track.durationMs()));
            }
        }
        if (!toInsert.isEmpty()) {
            playedTracks.saveAll(toInsert);
        }
        persistedPlayedCounts.put(party.getId(), savedIds.size());
    }

    private Snapshot snapshot(PartyRoom party) {
        List<TrackCatalog.Track> played = playedTracks.findAllByPartyRoom_IdOrderByPositionAsc(party.getId())
                .stream()
                .map(item -> new TrackCatalog.Track(item.getTrackId(), item.getTitle(),
                        item.getArtist(), item.getImageUrl(), item.getDurationMs()))
                .toList();
        persistedPlayedCounts.put(party.getId(), played.size());
        return new Snapshot(queue(party), played, party.getPlaybackRevision(),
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
