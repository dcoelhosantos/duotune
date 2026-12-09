package br.com.duotune.service;

import br.com.duotune.dto.MultiTuneGroupDtos.CreateGroupRequest;
import br.com.duotune.dto.MultiTuneGroupDtos.GroupInfo;
import br.com.duotune.dto.MultiTuneGroupDtos.GroupMemberInfo;
import br.com.duotune.dto.MultiTuneGroupDtos.InviteCodeResponse;
import br.com.duotune.dto.MultiTuneGroupDtos.JoinGroupRequest;
import br.com.duotune.exception.BusinessException;
import br.com.duotune.model.MultiTuneGroup;
import br.com.duotune.model.User;
import br.com.duotune.model.enums.MultiTuneGroupStatus;
import br.com.duotune.repository.MultiTuneGroupMemberRepository;
import br.com.duotune.repository.MultiTuneGroupRepository;
import br.com.duotune.repository.UserRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MultiTuneGroupServiceTest {
    private UserRepository users;
    private MultiTuneGroupRepository groups;
    private MultiTuneGroupMemberRepository members;
    private Map<Long, MultiTuneGroup> storedGroups;
    private Map<String, User> storedUsersByEmail;
    private AtomicLong sequence;
    private AtomicReference<Instant> nowRef;
    private MultiTuneGroupService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        groups = mock(MultiTuneGroupRepository.class);
        members = mock(MultiTuneGroupMemberRepository.class);
        storedGroups = new HashMap<>();
        storedUsersByEmail = new HashMap<>();
        sequence = new AtomicLong(100L);
        nowRef = new AtomicReference<>(Instant.parse("2026-12-09T18:00:00Z"));

        Clock mutableClock = new Clock() {
            @Override
            public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override
            public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override
            public Instant instant() { return nowRef.get(); }
        };

        when(users.findByEmail(anyString())).thenAnswer(invocation ->
                Optional.ofNullable(storedUsersByEmail.get(invocation.getArgument(0))));
        when(users.lockParticipants(anyList())).thenReturn(List.of());

        when(groups.existsByInviteCode(anyString())).thenAnswer(invocation -> {
            String code = invocation.getArgument(0);
            return storedGroups.values().stream().anyMatch(g -> code.equalsIgnoreCase(g.getInviteCode()));
        });
        when(groups.save(any(MultiTuneGroup.class))).thenAnswer(invocation -> {
            MultiTuneGroup group = invocation.getArgument(0);
            if (group.getId() == null) {
                group.setId(sequence.incrementAndGet());
            }
            storedGroups.put(group.getId(), group);
            return group;
        });
        when(groups.findDetailedById(anyLong())).thenAnswer(invocation ->
                Optional.ofNullable(storedGroups.get(invocation.getArgument(0))));
        when(groups.findByIdForUpdate(anyLong())).thenAnswer(invocation ->
                Optional.ofNullable(storedGroups.get(invocation.getArgument(0))));
        when(groups.findIdByInviteCodeIgnoreCase(anyString())).thenAnswer(invocation -> {
            String code = invocation.getArgument(0);
            return storedGroups.values().stream()
                    .filter(g -> code.equalsIgnoreCase(g.getInviteCode()))
                    .map(MultiTuneGroup::getId)
                    .findFirst();
        });
        when(groups.findGroupIdsByMemberUserIdAndStatusIn(anyLong(), anyCollection())).thenAnswer(invocation -> {
            Long userId = invocation.getArgument(0);
            Collection<MultiTuneGroupStatus> statuses = invocation.getArgument(1);
            return storedGroups.values().stream()
                    .filter(g -> statuses.contains(g.getStatus()) && g.containsUser(userId))
                    .map(MultiTuneGroup::getId)
                    .toList();
        });
        when(groups.findCurrentByMemberUserId(anyLong())).thenCallRealMethod();
        when(groups.findActiveByMemberUserId(anyLong())).thenCallRealMethod();

        when(members.existsByUser_IdAndGroup_StatusIn(anyLong(), anyCollection())).thenAnswer(invocation -> {
            Long userId = invocation.getArgument(0);
            Collection<MultiTuneGroupStatus> statuses = invocation.getArgument(1);
            return storedGroups.values().stream()
                    .anyMatch(g -> statuses.contains(g.getStatus()) && g.containsUser(userId));
        });

        for (long id = 1; id <= 12; id++) {
            User user = new User();
            user.setId(id);
            user.setName("Participante " + id);
            user.setEmail("user" + id + "@multitune.com");
            storedUsersByEmail.put(user.getEmail(), user);
        }

        service = new MultiTuneGroupService(users, groups, members, mutableClock);
    }

    @Test
    void groupStartsFormingAndBecomesActiveOnlyWhenMinimumOfThreeParticipantsIsReached() {
        GroupInfo created = service.create("user1@multitune.com", new CreateGroupRequest("  Galera da Facul  "));

        assertEquals("Galera da Facul", created.name());
        assertEquals(MultiTuneGroupStatus.FORMING, created.status());
        assertFalse(created.ready());
        assertEquals(1, created.participantsCount());
        assertEquals(3, created.minParticipants());
        assertEquals(10, created.maxParticipants());
        assertTrue(created.inviteCode().startsWith("MLT-"));
        assertEquals(nowRef.get().plus(Duration.ofHours(24)), created.inviteExpiresAt());
        assertTrue(service.findActiveGroupFor(1L).isEmpty());
        BusinessException minNotMet1 = assertThrows(BusinessException.class, () -> service.requireActiveGroupFor(1L));
        assertEquals("GROUP_MIN_PARTICIPANTS_NOT_MET", minNotMet1.getCode());

        GroupInfo withTwo = service.join("user2@multitune.com", new JoinGroupRequest(created.inviteCode().toLowerCase()));
        assertEquals(MultiTuneGroupStatus.FORMING, withTwo.status());
        assertFalse(withTwo.ready());
        assertEquals(2, withTwo.participantsCount());
        assertTrue(service.findActiveGroupFor(2L).isEmpty());

        GroupInfo withThree = service.join("user3@multitune.com", new JoinGroupRequest(created.inviteCode()));
        assertEquals(MultiTuneGroupStatus.ACTIVE, withThree.status());
        assertTrue(withThree.ready());
        assertNotNull(withThree.activatedAt());
        assertEquals(3, withThree.participantsCount());
        assertTrue(service.findActiveGroupFor(1L).isPresent());
        assertEquals(created.id(), service.requireActiveGroupFor(3L).getId());
    }

    @Test
    void groupEnforcesMaximumOfTenParticipantsAndRejectsEleventhUser() {
        GroupInfo created = service.create("user1@multitune.com", new CreateGroupRequest("Turma PDS"));
        for (int i = 2; i <= 10; i++) {
            GroupInfo joined = service.join("user" + i + "@multitune.com", new JoinGroupRequest(created.inviteCode()));
            assertEquals(i, joined.participantsCount());
        }

        GroupInfo full = service.current("user1@multitune.com");
        assertEquals(MultiTuneGroupStatus.ACTIVE, full.status());
        assertEquals(10, full.participantsCount());

        BusinessException fullError = assertThrows(BusinessException.class,
                () -> service.join("user11@multitune.com", new JoinGroupRequest(created.inviteCode())));
        assertEquals("GROUP_FULL", fullError.getCode());

        // Ao sair um participante, a 10ª vaga fica livre novamente.
        service.leave("user10@multitune.com");
        GroupInfo afterJoin = service.join("user11@multitune.com", new JoinGroupRequest(created.inviteCode()));
        assertEquals(10, afterJoin.participantsCount());
        assertEquals(MultiTuneGroupStatus.ACTIVE, afterJoin.status());
    }

    @Test
    void leavingBelowThreeRevertsToFormingAndLastMemberClosesGroup() {
        GroupInfo created = service.create("user1@multitune.com", new CreateGroupRequest("Grupo Teste"));
        service.join("user2@multitune.com", new JoinGroupRequest(created.inviteCode()));
        service.join("user3@multitune.com", new JoinGroupRequest(created.inviteCode()));
        assertEquals(MultiTuneGroupStatus.ACTIVE, service.current("user1@multitune.com").status());

        service.leave("user3@multitune.com");
        GroupInfo withTwo = service.current("user1@multitune.com");
        assertEquals(MultiTuneGroupStatus.FORMING, withTwo.status());
        assertFalse(withTwo.ready());
        assertTrue(service.findActiveGroupFor(1L).isEmpty());

        service.leave("user2@multitune.com");
        service.leave("user1@multitune.com");

        MultiTuneGroup closed = storedGroups.get(created.id());
        assertEquals(MultiTuneGroupStatus.CLOSED, closed.getStatus());
        assertNotNull(closed.getClosedAt());
        assertTrue(closed.getMembers().isEmpty());

        // Após sair, o usuário pode criar um novo grupo normalmente.
        GroupInfo secondGroup = service.create("user1@multitune.com", new CreateGroupRequest("Novo Grupo"));
        assertNotEquals(created.id(), secondGroup.id());
        assertEquals(1, secondGroup.participantsCount());
    }

    @Test
    void inviteCodeExpiresAfter24HoursAndCanBeRegeneratedByAnyMember() {
        GroupInfo created = service.create("user1@multitune.com", new CreateGroupRequest("Festa dos Amigos"));
        service.join("user2@multitune.com", new JoinGroupRequest(created.inviteCode()));

        // Avança 24 horas exatas -> código expira.
        nowRef.set(nowRef.get().plus(Duration.ofHours(24)));

        BusinessException expired = assertThrows(BusinessException.class,
                () -> service.join("user3@multitune.com", new JoinGroupRequest(created.inviteCode())));
        assertEquals("GROUP_INVITE_EXPIRED", expired.getCode());

        // Outro participante (user2) regenera o código para convidar mais pessoas.
        InviteCodeResponse renewed = service.regenerateInviteCode("user2@multitune.com");
        assertEquals(created.id(), renewed.groupId());
        assertTrue(renewed.inviteCode().startsWith("MLT-"));
        assertEquals(nowRef.get().plus(Duration.ofHours(24)), renewed.inviteExpiresAt());

        GroupInfo activated = service.join("user3@multitune.com", new JoinGroupRequest(renewed.inviteCode()));
        assertEquals(MultiTuneGroupStatus.ACTIVE, activated.status());
        assertEquals(3, activated.participantsCount());
    }

    @Test
    void userCanOnlyBelongToOneOpenGroupAtATime() {
        GroupInfo groupA = service.create("user1@multitune.com", new CreateGroupRequest("Grupo A"));
        GroupInfo groupB = service.create("user2@multitune.com", new CreateGroupRequest("Grupo B"));

        BusinessException createSecond = assertThrows(BusinessException.class,
                () -> service.create("user1@multitune.com", new CreateGroupRequest("Outro Grupo")));
        assertEquals("ALREADY_IN_GROUP", createSecond.getCode());

        BusinessException joinOther = assertThrows(BusinessException.class,
                () -> service.join("user1@multitune.com", new JoinGroupRequest(groupB.inviteCode())));
        assertEquals("ALREADY_IN_GROUP", joinOther.getCode());

        BusinessException joinSame = assertThrows(BusinessException.class,
                () -> service.join("user1@multitune.com", new JoinGroupRequest(groupA.inviteCode())));
        assertEquals("ALREADY_IN_GROUP", joinSame.getCode());
    }

    @Test
    void participantsEndpointReturnsAssociatedAccountsAndRejectsNonMembers() {
        GroupInfo created = service.create("user1@multitune.com", new CreateGroupRequest("Banda UFRN"));
        service.join("user2@multitune.com", new JoinGroupRequest(created.inviteCode()));
        service.join("user3@multitune.com", new JoinGroupRequest(created.inviteCode()));

        List<GroupMemberInfo> list = service.participants("user2@multitune.com", created.id());
        assertEquals(3, list.size());
        assertEquals(1L, list.get(0).userId());
        assertTrue(list.get(0).creator());
        assertEquals(2L, list.get(1).userId());
        assertFalse(list.get(1).creator());
        assertEquals(3L, list.get(2).userId());

        BusinessException outsider = assertThrows(BusinessException.class,
                () -> service.participants("user4@multitune.com", created.id()));
        assertEquals("NOT_GROUP_MEMBER", outsider.getCode());
    }
}
