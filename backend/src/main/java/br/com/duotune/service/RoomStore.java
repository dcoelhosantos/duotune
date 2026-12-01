package br.com.duotune.service;

import br.com.duotune.dto.RoomDtos.ChatMessage;
import br.com.duotune.dto.RoomDtos.QueueEntry;
import br.com.duotune.framework.model.ParticipantGroup;
import br.com.duotune.port.music.TrackCatalog;
import br.com.duotune.port.room.RoomStatePersistence;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** Armazenamento local. O RoomService protege cada Room com synchronized(room). */
@Component
public class RoomStore {
    record ReadyLease(String clientId, long expiresAt) {}
    record Connection(Long userId, Set<String> subscriptions) {}
    static class Room {
        volatile ParticipantGroup participantGroup;
        long version;
        long playbackRevision;
        boolean playing;
        long positionMs;
        long updatedAt = System.currentTimeMillis();
        long lastPersistedAt;
        final List<QueueEntry> queue = new ArrayList<>();
        final List<TrackCatalog.Track> playedTracks = new ArrayList<>();
        final Set<String> playedTrackIds = new HashSet<>();
        final Map<Long, ReadyLease> ready = new HashMap<>();
        final Map<String, Connection> connections = new HashMap<>();
        final Deque<ChatMessage> messages = new ArrayDeque<>();
        final Map<Long, Instant> lastMessageAt = new HashMap<>();

        void recordPlayedTrack(TrackCatalog.Track track) {
            if (track == null || track.id() == null || track.id().isBlank()) return;
            if (playedTrackIds.add(track.id())) {
                playedTracks.add(track);
            }
        }
    }

    private final Map<Long, Room> rooms = new ConcurrentHashMap<>();
    private final Map<String, Long> sessionRooms = new ConcurrentHashMap<>();
    private final RoomStatePersistence persistence;

    public RoomStore(ObjectProvider<RoomStatePersistence> persistenceProvider) {
        this.persistence = persistenceProvider.getIfAvailable();
    }

    Room getOrCreate(ParticipantGroup group) {
        Room room = rooms.computeIfAbsent(group.id(), key -> restore(group));
        room.participantGroup = group;
        return room;
    }

    private Room restore(ParticipantGroup group) {
        Room room = new Room();
        room.participantGroup = group;
        if (persistence == null) return room;

        persistence.load(group.id()).ifPresent(saved -> {
            room.queue.addAll(saved.queue());
            saved.playedTracks().forEach(room::recordPlayedTrack);
            room.playbackRevision = saved.playbackRevision();
            room.playing = false;
            room.positionMs = saved.positionMs();
            room.updatedAt = System.currentTimeMillis();
            room.lastPersistedAt = room.updatedAt;
        });
        return room;
    }

    void persist(Long id, Room room, long positionMs) {
        if (persistence == null) return;
        long now = System.currentTimeMillis();
        room.positionMs = positionMs;
        room.updatedAt = now;
        room.lastPersistedAt = now;
        persistence.save(id, new RoomStatePersistence.Snapshot(
                List.copyOf(room.queue), List.copyOf(room.playedTracks),
                room.playbackRevision, room.playing, room.positionMs, room.updatedAt));
    }

    void persistPositionIfDue(Long id, Room room, long positionMs) {
        long now = System.currentTimeMillis();
        if (persistence == null || !room.playing || now - room.lastPersistedAt < 5000) return;
        persist(id, room, positionMs);
    }

    Room get(Long id) { return rooms.get(id); }
    void remove(Long id) {
        rooms.remove(id);
        sessionRooms.entrySet().removeIf(entry -> id.equals(entry.getValue()));
    }
    Long roomIdForSession(String session) { return sessionRooms.get(session); }
    void bindSession(String session, Long id) { sessionRooms.put(session, id); }
    void unbindSession(String session, Long id) { sessionRooms.remove(session, id); }
    void forEach(BiConsumer<Long, Room> action) { rooms.forEach(action); }
}
