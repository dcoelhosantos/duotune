package br.com.duotune.service;

import br.com.duotune.port.room.RoomSessionAccess;
import br.com.duotune.framework.model.GroupParticipant;
import br.com.duotune.framework.model.ParticipantGroup;
import br.com.duotune.framework.policy.MusicRoomPolicy;
import br.com.duotune.framework.policy.ParticipantLinkPolicy;
import br.com.duotune.dto.RoomDtos.*;
import br.com.duotune.service.RoomStore.*;
import br.com.duotune.integration.room.RoomPublisher;
import br.com.duotune.port.music.TrackCatalog;
import br.com.duotune.model.User;
import br.com.duotune.repository.UserRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import br.com.duotune.exception.ApplicationException;
import br.com.duotune.exception.ErrorType;

import java.time.Instant;
import java.util.*;

@Service
@org.springframework.scheduling.annotation.EnableScheduling
public class RoomService {
    private final TrackCatalog catalog;
    private final RoomPlaylistService playlists;
    private final UserRepository users;
    private final ParticipantLinkPolicy participantLinks;
    private final MusicRoomPolicy roomPolicy;
    private final RoomPublisher publisher;
    private final RoomSessionAccess access;
    private final RoomStore rooms;

    public RoomService(UserRepository users, ParticipantLinkPolicy participantLinks, MusicRoomPolicy roomPolicy,
            RoomPublisher publisher, RoomSessionAccess access, TrackCatalog catalog,
            RoomPlaylistService playlists, RoomStore rooms) {
        this.rooms = rooms;
        this.playlists = playlists;
        this.catalog = catalog;
        this.users = users;
        this.participantLinks = participantLinks;
        this.roomPolicy = roomPolicy;
        this.publisher = publisher;
        this.access = access;
    }

    private User user(String email) {
        return users.findByEmail(email).orElseThrow(() -> new ApplicationException(ErrorType.UNAUTHENTICATED, "Entre novamente para acessar a sala."));
    }
    private ParticipantGroup group(User user) {
        return participantLinks.findActiveGroupFor(user.getId())
                .orElseThrow(() -> new ApplicationException(ErrorType.CONFLICT, participantLinks.noActiveGroupMessage()));
    }

    private boolean playbackReady(Room room) {
        ParticipantGroup group = room.participantGroup;
        if (group == null) return false;
        Set<Long> readyAccountIds = ready(room).stream().map(ReadyUser::userId).collect(java.util.stream.Collectors.toSet());
        return roomPolicy.canStartPlayback(group, readyAccountIds);
    }

    private void requireQueueControl(ParticipantGroup group, Long accountId) {
        if (!roomPolicy.canManageQueue(group, accountId)) {
            throw new ApplicationException(ErrorType.FORBIDDEN, roomPolicy.queuePermissionDeniedMessage());
        }
    }

    private void requirePlaybackEnable(ParticipantGroup group, Long accountId) {
        if (!roomPolicy.canEnablePlayback(group, accountId)) {
            throw new ApplicationException(ErrorType.FORBIDDEN, roomPolicy.playbackPermissionDeniedMessage());
        }
    }

    private void requirePlaybackControl(ParticipantGroup group, Long accountId) {
        if (!roomPolicy.canControlPlayback(group, accountId)) {
            throw new ApplicationException(ErrorType.FORBIDDEN, roomPolicy.playbackPermissionDeniedMessage());
        }
    }

    @Transactional(readOnly = true)
    public RoomInfo current(String email) {
        User user = user(email);
        ParticipantGroup group = group(user);
        Long id = group.id();
        Room room = rooms.getOrCreate(group);
        synchronized (room) {
            List<Member> members = group.participants().stream()
                    .map(participant -> new Member(participant.accountId(), participant.name(), participant.profileImageUrl()))
                    .toList();
            return new RoomInfo(id, user.getId(), members, state(id, room));
        }
    }

    public void closePartyRoom(Long partyId) {
        Room room = rooms.get(partyId);
        if (room == null) return;
        synchronized (room) {
            if (room.playing) playbackChanged(room, position(room), false);
            room.version++;
            rooms.persist(partyId, room, position(room));
            publisher.publish(partyId, state(partyId, room));
            rooms.remove(partyId);
        }
    }

    public State enqueueApprovedTrack(String email, Long expectedGroupId, TrackCatalog.Track track) {
        User user = user(email);
        ParticipantGroup group = group(user);
        if (!Objects.equals(group.id(), expectedGroupId)) {
            throw new ApplicationException(ErrorType.CONFLICT, participantLinks.groupChangedMessage());
        }
        Room room = rooms.getOrCreate(group);
        synchronized (room) {
            requireQueueControl(group, user.getId());
            if (room.queue.size() >= 99) {
                throw new ApplicationException(ErrorType.CONFLICT, "A fila comporta até 99 músicas.");
            }
            room.queue.add(new QueueEntry(UUID.randomUUID().toString(), track, user.getId()));
            if (room.queue.size() == 1) playbackChanged(room, 0, false);
            return publish(group.id(), room);
        }
    }

    public State roomStateForParty(ParticipantGroup group) {
        Room room = rooms.getOrCreate(group);
        synchronized (room) {
            return state(group.id(), room);
        }
    }

    public State enqueueVotedTrack(ParticipantGroup group, TrackCatalog.Track track, Long addedByUserId) {
        Room room = rooms.getOrCreate(group);
        synchronized (room) {
            if (room.queue.size() >= 99) {
                throw new ApplicationException(ErrorType.CONFLICT, "A fila comporta até 99 músicas.");
            }
            room.queue.add(new QueueEntry(UUID.randomUUID().toString(), track, addedByUserId));
            if (room.queue.size() == 1) playbackChanged(room, 0, false);
            return publish(group.id(), room);
        }
    }

    public int onlineMemberCount(ParticipantGroup group) {
        if (group == null || group.id() == null || group.participants() == null) return 0;
        Room room = rooms.get(group.id());
        if (room == null) return 0;
        Set<Long> memberIds = group.participants().stream()
                .map(GroupParticipant::accountId)
                .filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
        synchronized (room) {
            return (int) online(room).stream().filter(memberIds::contains).count();
        }
    }

    public boolean isOnlineInGroup(Long groupId, Long userId) {
        if (groupId == null || userId == null) return false;
        Room room = rooms.get(groupId);
        if (room == null) return false;
        synchronized (room) {
            return online(room).contains(userId);
        }
    }

    @Transactional(readOnly = true)
    public State chat(String email, ChatRequest request) {
        User user = user(email);
        ParticipantGroup group = group(user);
        Long id = group.id();
        String text = request.text() == null ? "" : request.text().strip();
        if (text.isEmpty() || text.length() > 800) {
            throw new ApplicationException(ErrorType.INVALID_INPUT, "Escreva uma mensagem de até 800 caracteres.");
        }
        try { UUID.fromString(request.clientId()); }
        catch (Exception error) { throw new ApplicationException(ErrorType.INVALID_INPUT, "Identificador da mensagem inválido. Tente novamente."); }
        Room room = rooms.getOrCreate(group);
        synchronized (room) {
            if (!online(room).contains(user.getId())) {
                throw new ApplicationException(ErrorType.CONFLICT, "Conecte-se à sala antes de enviar uma mensagem.");
            }
            if (room.messages.stream().anyMatch(message -> message.senderId().equals(user.getId()) && message.clientId().equals(request.clientId()))) {
                return state(id, room);
            }
            Instant now = Instant.now();
            Instant previous = room.lastMessageAt.get(user.getId());
            if (previous != null && previous.plusMillis(500).isAfter(now)) {
                throw new ApplicationException(ErrorType.RATE_LIMITED, "Aguarde um instante antes de enviar outra mensagem.");
            }
            room.lastMessageAt.put(user.getId(), now);
            room.messages.addLast(new ChatMessage(UUID.randomUUID().toString(), request.clientId(), user.getId(), user.getName(), text, now));
            while (room.messages.size() > 30) room.messages.removeFirst();
            room.version++;
            State state = state(id, room);
            publisher.publish(id, state);
            return state;
        }
    }

    private List<Long> online(Room room) {
        return room.connections.entrySet().stream().filter(entry -> access.isSessionActive(entry.getKey()))
                .map(entry -> entry.getValue().userId()).distinct().sorted().toList();
    }
    private List<ReadyUser> ready(Room room) {
        var online = online(room);
        long now = System.currentTimeMillis();
        return room.ready.entrySet().stream()
                .filter(e -> e.getValue().expiresAt() > now && online.contains(e.getKey()) && access.isClientActive(e.getKey(), e.getValue().clientId()))
                .map(e -> new ReadyUser(e.getKey(), e.getValue().clientId())).toList();
    }

    private long position(Room room) {
        long elapsed = room.playing ? Math.max(0, System.currentTimeMillis() - room.updatedAt) : 0;
        return room.queue.isEmpty() ? 0 : Math.min(room.queue.get(0).track().durationMs(), room.positionMs + elapsed);
    }

    private void playbackChanged(Room room, long position, boolean playing) {
        room.positionMs = position;
        room.playing = playing;
        room.updatedAt = System.currentTimeMillis();
        room.playbackRevision++;
        if (playing && !room.queue.isEmpty()) {
            room.recordPlayedTrack(room.queue.get(0).track());
        }
    }

    @EventListener
    public void onPartyParticipantsChanged(PartyParticipantsChangedEvent event) {
        if (event == null || event.partyId() == null) return;
        Room room = rooms.get(event.partyId());
        if (room == null) return;
        ParticipantGroup currentGroup = room.participantGroup;
        if (currentGroup == null) return;
        Long hostAccountId = currentGroup.participants().stream()
                .map(GroupParticipant::accountId)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
        if (hostAccountId == null) return;
        participantLinks.findActiveGroupFor(hostAccountId)
                .filter(updated -> Objects.equals(updated.id(), event.partyId()))
                .ifPresent(updated -> {
                    synchronized (room) {
                        room.participantGroup = updated;
                        room.version++;
                        publisher.publish(event.partyId(), state(event.partyId(), room));
                    }
                });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onMultiTuneGroupParticipantsChanged(MultiTuneGroupParticipantsChangedEvent event) {
        if (event == null || event.groupId() == null) return;
        Room room = rooms.get(event.groupId());
        if (room == null) return;
        if (!event.active()) {
            synchronized (room) {
                if (room.playing) playbackChanged(room, position(room), false);
                room.version++;
                rooms.persist(event.groupId(), room, position(room));
                rooms.remove(event.groupId());
            }
            return;
        }

        ParticipantGroup currentGroup = room.participantGroup;
        if (currentGroup == null) return;
        Long remainingAccountId = currentGroup.participants().stream()
                .map(GroupParticipant::accountId)
                .filter(Objects::nonNull)
                .filter(id -> !Objects.equals(id, event.removedUserId()))
                .findFirst()
                .orElse(null);
        if (remainingAccountId == null) return;

        participantLinks.findActiveGroupFor(remainingAccountId)
                .filter(updated -> Objects.equals(updated.id(), event.groupId()))
                .ifPresent(updated -> {
                    synchronized (room) {
                        room.participantGroup = updated;
                        boolean playbackUpdated = false;
                        if (event.removedUserId() != null) {
                            List<String> removedSessions = room.connections.entrySet().stream()
                                    .filter(entry -> Objects.equals(entry.getValue().userId(), event.removedUserId()))
                                    .map(Map.Entry::getKey)
                                    .toList();
                            for (String sessionId : removedSessions) {
                                room.connections.remove(sessionId);
                                rooms.unbindSession(sessionId, event.groupId());
                            }
                            room.ready.remove(event.removedUserId());
                            if (room.playing && !playbackReady(room)) {
                                playbackChanged(room, position(room), false);
                                playbackUpdated = true;
                            }
                        }
                        room.version++;
                        if (playbackUpdated) {
                            rooms.persist(event.groupId(), room, position(room));
                        }
                        publisher.publish(event.groupId(), state(event.groupId(), room));
                    }
                });
    }

    private List<Member> members(Room room) {
        ParticipantGroup group = room.participantGroup;
        if (group == null) return List.of();
        return group.participants().stream()
                .map(participant -> new Member(participant.accountId(), participant.name(), participant.profileImageUrl()))
                .toList();
    }

    private State state(Long id, Room room) {
        return new State(id, room.version, online(room), List.copyOf(room.messages), List.copyOf(room.queue),
                new Playback(room.playbackRevision, room.playing, room.positionMs, room.updatedAt),
                ready(room), System.currentTimeMillis(), members(room));
    }

    private State publish(Long id, Room room) {
        room.version++;
        rooms.persist(id, room, position(room));
        State state = state(id, room);
        publisher.publish(id, state);
        return state;
    }

    private void requireOnline(Room room, Long userId) {
        if (!online(room).contains(userId)) throw new ApplicationException(ErrorType.CONFLICT, "Entre na sala para alterar a fila ou o player.");
    }

    public State addTrack(String email, AddTrackRequest request) {
        User user = user(email);
        ParticipantGroup group = group(user);
        Long id = group.id();
        Room room = rooms.getOrCreate(group);
        synchronized (room) { requireOnline(room, user.getId()); requireQueueControl(group, user.getId()); }
        var track = catalog.track(email, request.trackId());
        synchronized (room) {
            requireOnline(room, user.getId());
            requireQueueControl(group, user.getId());
            if (room.queue.size() >= 99) throw new ApplicationException(ErrorType.CONFLICT, "A fila comporta até 99 músicas.");
            room.queue.add(new QueueEntry(UUID.randomUUID().toString(), track, user.getId()));
            if (room.queue.size() == 1) playbackChanged(room, 0, false);
            return publish(id, room);
        }
    }

    public State addPlaylist(String email, Long playlistId, AddPlaylistRequest request) {
        User user = user(email);
        ParticipantGroup group = group(user);
        Long id = group.id();
        Room room = rooms.getOrCreate(group);
        synchronized (room) { requireOnline(room, user.getId()); requireQueueControl(group, user.getId()); }

        var tracks = playlists.select(playlistId, email, request == null ? null : request.trackIds());
        int count = tracks.size();
        synchronized (room) { requirePlaylistCapacity(room, count); }

        // Resolve todas as faixas antes de alterar a fila: falhas não deixam uma importação parcial.
        List<QueueEntry> entries = new ArrayList<>();
        for (var item : tracks) {
            var track = playlists.resolve(playlistId, item, email);
            entries.add(new QueueEntry(UUID.randomUUID().toString(), track, user.getId()));
        }
        ParticipantGroup currentGroup = group(user);
        if (!id.equals(currentGroup.id())) throw new ApplicationException(ErrorType.CONFLICT, participantLinks.groupChangedMessage());
        rooms.getOrCreate(currentGroup);
        synchronized (room) {
            requireOnline(room, user.getId());
            requireQueueControl(currentGroup, user.getId());
            requirePlaylistCapacity(room, count);
            boolean empty = room.queue.isEmpty();
            room.queue.addAll(entries);
            if (empty) playbackChanged(room, 0, false);
            return publish(id, room);
        }
    }

    private void requirePlaylistCapacity(Room room, int count) {
        int available = 99 - room.queue.size();
        if (count > available) throw new ApplicationException(ErrorType.CONFLICT,
                "A seleção tem " + count + " músicas e restam " + available + " vagas na fila (limite de 99). Nenhuma música foi adicionada.");
    }

    public State removeTrack(String email, String entryId) {
        User user = user(email);
        ParticipantGroup group = group(user);
        Long id = group.id();
        Room room = rooms.getOrCreate(group);
        synchronized (room) {
            requireOnline(room, user.getId());
            requireQueueControl(group, user.getId());
            boolean current = !room.queue.isEmpty() && room.queue.get(0).id().equals(entryId);
            boolean removed = room.queue.removeIf(entry -> entry.id().equals(entryId));
            if (!removed) return state(id, room);
            if (current) playbackChanged(room, 0, room.playing && !room.queue.isEmpty() && playbackReady(room));
            return publish(id, room);
        }
    }

    public State readiness(String email, ReadyRequest request) {
        User user = user(email);
        ParticipantGroup group = group(user);
        Long id = group.id();
        if (request.clientId() == null || !request.clientId().matches("[a-fA-F0-9-]{36}"))
            throw new ApplicationException(ErrorType.INVALID_INPUT, "Identificador do player inválido.");
        Room room = rooms.getOrCreate(group);
        boolean verify;
        synchronized (room) {
            requirePlaybackEnable(group, user.getId());
            if (request.ready()) requireOnline(room, user.getId());
            var lease = room.ready.get(user.getId());
            verify = request.ready() && (lease == null || lease.expiresAt() <= System.currentTimeMillis() || !lease.clientId().equals(request.clientId()));
        }
        if (verify) catalog.requirePremium(email);
        synchronized (room) {
            requirePlaybackEnable(group, user.getId());
            if (request.ready()) {
                requireOnline(room, user.getId());
                if (!access.isClientActive(user.getId(), request.clientId()))
                    throw new ApplicationException(ErrorType.CONFLICT, "Reconecte esta aba à sala antes de habilitar o áudio.");
                var existing = room.ready.get(user.getId());
                long now = System.currentTimeMillis();
                boolean renewingSameClient = existing != null && existing.expiresAt() > now && existing.clientId().equals(request.clientId());
                if (existing != null && existing.expiresAt() > now && !existing.clientId().equals(request.clientId()))
                    throw new ApplicationException(ErrorType.CONFLICT, "Seu áudio já está habilitado em outra aba. Saia da sala nessa aba primeiro.");
                for (var participant : ready(room)) {
                    if (!participant.userId().equals(user.getId())) {
                        var partner = users.findById(participant.userId()).orElse(null);
                        if (partner != null && user.getSpotifyId() != null && user.getSpotifyId().equals(partner.getSpotifyId()))
                            throw new ApplicationException(ErrorType.CONFLICT, "Cada participante deve conectar sua própria conta Spotify Premium.");
                    }
                }
                room.ready.put(user.getId(), new ReadyLease(request.clientId(), now + 90000));
                if (renewingSameClient && (!room.playing || playbackReady(room))) {
                    return state(id, room);
                }
            } else {
                var lease = room.ready.get(user.getId());
                if (lease != null && lease.clientId().equals(request.clientId())) room.ready.remove(user.getId());
            }
            if (room.playing && !playbackReady(room)) {
                if (!room.queue.isEmpty() && position(room) >= room.queue.get(0).track().durationMs()) {
                    room.queue.remove(0);
                    playbackChanged(room, 0, false);
                } else {
                    playbackChanged(room, position(room), false);
                }
            }
            return publish(id, room);
        }
    }

    public State playback(String email, PlaybackRequest request) {
        User user = user(email);
        ParticipantGroup group = group(user);
        Long id = group.id();
        Room room = rooms.getOrCreate(group);
        synchronized (room) {
            requireOnline(room, user.getId());
            requirePlaybackControl(group, user.getId());
            if (request.revision() != room.playbackRevision) throw new ApplicationException(ErrorType.CONFLICT, "O player mudou. Tente novamente.");
            if (!"PAUSE".equals(request.action()) && !playbackReady(room))
                throw new ApplicationException(ErrorType.CONFLICT, roomPolicy.playbackUnavailableMessage());
            if (room.queue.isEmpty()) throw new ApplicationException(ErrorType.CONFLICT, "Adicione uma música à fila.");
            switch (request.action() == null ? "" : request.action()) {
                case "PLAY" -> {
                    if (position(room) >= room.queue.get(0).track().durationMs()) {
                        room.queue.remove(0);
                        playbackChanged(room, 0, !room.queue.isEmpty());
                    } else {
                        playbackChanged(room, position(room), true);
                    }
                }
                case "PAUSE" -> playbackChanged(room, position(room), false);
                case "SEEK" -> {
                    if (request.positionMs() == null || request.positionMs() < 0 || request.positionMs() >= room.queue.get(0).track().durationMs())
                        throw new ApplicationException(ErrorType.INVALID_INPUT, "Posição da música inválida.");
                    playbackChanged(room, request.positionMs(), room.playing);
                }
                case "NEXT" -> {
                    room.queue.remove(0);
                    playbackChanged(room, 0, room.playing && !room.queue.isEmpty());
                }
                default -> throw new ApplicationException(ErrorType.INVALID_INPUT, "Comando de reprodução inválido.");
            }
            return publish(id, room);
        }
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 500)
    public void advancePlayback() {
        rooms.forEach((id, room) -> {
            synchronized (room) {
                if (!room.playing) return;
                if (!room.queue.isEmpty() && position(room) >= room.queue.get(0).track().durationMs()) {
                    room.queue.remove(0);
                    playbackChanged(room, 0, !room.queue.isEmpty() && playbackReady(room));
                    publish(id, room);
                } else if (!playbackReady(room)) {
                    playbackChanged(room, position(room), false);
                    publish(id, room);
                } else {
                    rooms.persistPositionIfDue(id, room, position(room));
                }
            }
        });
    }
    public void subscribe(String email, String destination, String sessionId, String subscriptionId) {
        User user = user(email);
        ParticipantGroup group = group(user);
        Long id = group.id();
        if (!publisher.isRoomDestination(id, destination) || sessionId == null || subscriptionId == null) return;
        Room room = rooms.getOrCreate(group);
        synchronized (room) {
            String session = sessionId;
            room.connections.computeIfAbsent(session, key -> new Connection(user.getId(), new HashSet<>()))
                    .subscriptions().add(subscriptionId);
            rooms.bindSession(session, id);
            room.version++;
            publisher.publish(id, state(id, room));
        }
    }

    public void leave(String session, String subscription) {
        if (session == null) return;
        Long id = rooms.roomIdForSession(session);
        if (id == null) return;
        Room room = rooms.get(id);
        if (room == null) return;
        synchronized (room) {
            Connection connection = room.connections.get(session);
            if (connection == null) return;
            if (subscription == null) connection.subscriptions().clear();
            else connection.subscriptions().remove(subscription);
            if (connection.subscriptions().isEmpty()) {
                room.connections.remove(session);
                rooms.unbindSession(session, id);
                if (!online(room).contains(connection.userId())) room.ready.remove(connection.userId());
                if (room.playing && !playbackReady(room)) playbackChanged(room, position(room), false);
            }
            room.version++;
            rooms.persist(id, room, position(room));
            publisher.publish(id, state(id, room));
        }
    }
}
