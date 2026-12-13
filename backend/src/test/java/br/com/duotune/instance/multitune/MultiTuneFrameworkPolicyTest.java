package br.com.duotune.instance.multitune;

import br.com.duotune.controller.DuoController;
import br.com.duotune.controller.DuoDedicationController;
import br.com.duotune.controller.MemoryPhotoController;
import br.com.duotune.controller.MusicalMatchController;
import br.com.duotune.framework.model.ExperienceRecordType;
import br.com.duotune.framework.model.GroupParticipant;
import br.com.duotune.framework.model.ParticipantGroup;
import br.com.duotune.framework.model.ParticipantRole;
import br.com.duotune.framework.policy.ExperienceRecordingPolicy;
import br.com.duotune.framework.policy.MusicRoomPolicy;
import br.com.duotune.framework.policy.ParticipantLinkPolicy;
import br.com.duotune.instance.duotune.DuoTuneExperienceRecordingPolicy;
import br.com.duotune.instance.duotune.DuoTuneInstanceConfiguration;
import br.com.duotune.instance.duotune.DuoTuneMusicRoomPolicy;
import br.com.duotune.instance.duotune.DuoTuneParticipantLinkPolicy;
import br.com.duotune.instance.partytune.PartyTuneExperienceRecordingPolicy;
import br.com.duotune.instance.partytune.PartyTuneInstanceConfiguration;
import br.com.duotune.instance.partytune.PartyTuneMusicRoomPolicy;
import br.com.duotune.instance.partytune.PartyTuneParticipantLinkPolicy;
import br.com.duotune.model.MultiTuneGroup;
import br.com.duotune.model.User;
import br.com.duotune.repository.DuoRepository;
import br.com.duotune.repository.MultiTuneGroupRepository;
import br.com.duotune.repository.PartyRoomPlayedTrackRepository;
import br.com.duotune.repository.PartyRoomRepository;
import br.com.duotune.service.DuoDedicationService;
import br.com.duotune.service.DuoService;
import br.com.duotune.service.MemoryPhotoService;
import br.com.duotune.service.MusicalMatchService;
import br.com.duotune.service.PartyGuestSessionService;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MultiTuneFrameworkPolicyTest {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(
                    DuoTuneInstanceConfiguration.class,
                    PartyTuneInstanceConfiguration.class,
                    MultiTuneInstanceConfiguration.class)
            .withBean(DuoRepository.class, () -> mock(DuoRepository.class))
            .withBean(PartyRoomRepository.class, () -> mock(PartyRoomRepository.class))
            .withBean(PartyGuestSessionService.class, () -> mock(PartyGuestSessionService.class))
            .withBean(PartyRoomPlayedTrackRepository.class, () -> mock(PartyRoomPlayedTrackRepository.class))
            .withBean(MultiTuneGroupRepository.class, () -> mock(MultiTuneGroupRepository.class));

    @Test
    void selectsMultiTunePoliciesWhenFrameworkInstanceIsMultiTune() {
        contextRunner
                .withPropertyValues("framework.instance=multitune")
                .run(context -> {
                    assertInstanceOf(MultiTuneParticipantLinkPolicy.class, context.getBean(ParticipantLinkPolicy.class));
                    assertInstanceOf(MultiTuneMusicRoomPolicy.class, context.getBean(MusicRoomPolicy.class));
                    assertInstanceOf(MultiTuneExperienceRecordingPolicy.class, context.getBean(ExperienceRecordingPolicy.class));
                });
    }

    @Test
    void preservesDuoTuneAndPartyTunePoliciesWhenOtherInstancesAreSelected() {
        contextRunner.run(context -> {
            assertInstanceOf(DuoTuneParticipantLinkPolicy.class, context.getBean(ParticipantLinkPolicy.class));
            assertInstanceOf(DuoTuneMusicRoomPolicy.class, context.getBean(MusicRoomPolicy.class));
            assertInstanceOf(DuoTuneExperienceRecordingPolicy.class, context.getBean(ExperienceRecordingPolicy.class));
        });

        contextRunner
                .withPropertyValues("framework.instance=duotune")
                .run(context -> {
                    assertInstanceOf(DuoTuneParticipantLinkPolicy.class, context.getBean(ParticipantLinkPolicy.class));
                    assertInstanceOf(DuoTuneMusicRoomPolicy.class, context.getBean(MusicRoomPolicy.class));
                    assertInstanceOf(DuoTuneExperienceRecordingPolicy.class, context.getBean(ExperienceRecordingPolicy.class));
                });

        contextRunner
                .withPropertyValues("framework.instance=partytune")
                .run(context -> {
                    assertInstanceOf(PartyTuneParticipantLinkPolicy.class, context.getBean(ParticipantLinkPolicy.class));
                    assertInstanceOf(PartyTuneMusicRoomPolicy.class, context.getBean(MusicRoomPolicy.class));
                    assertInstanceOf(PartyTuneExperienceRecordingPolicy.class, context.getBean(ExperienceRecordingPolicy.class));
                });
    }

    @Test
    void participantPolicyAdaptsActiveMultiTuneGroupToFrameworkModel() {
        MultiTuneGroupRepository groups = mock(MultiTuneGroupRepository.class);
        Instant now = Instant.now();
        MultiTuneGroup group = new MultiTuneGroup();
        group.setId(25L);
        group.addMember(user(1L, "Ana"), now);
        group.addMember(user(2L, "Bia"), now.plusSeconds(1));
        group.addMember(user(3L, "Caio"), now.plusSeconds(2));
        when(groups.findActiveByMemberUserId(2L)).thenReturn(Optional.of(group));

        var policy = new MultiTuneParticipantLinkPolicy(groups);
        ParticipantGroup adapted = policy.findActiveGroupFor(2L).orElseThrow();

        assertEquals(25L, adapted.id());
        assertEquals(List.of(1L, 2L, 3L), adapted.participants().stream().map(GroupParticipant::accountId).toList());
        assertTrue(adapted.participants().stream().allMatch(member -> member.role() == ParticipantRole.MEMBER));
        assertTrue(policy.findActiveGroupFor(null).isEmpty());
    }

    @Test
    void roomPolicyRequiresVotingForQueueAndAtLeastTwoReadyMembersForPlayback() {
        ParticipantGroup group = new ParticipantGroup(25L, List.of(
                participant(1L), participant(2L), participant(3L), participant(4L)));
        var policy = new MultiTuneMusicRoomPolicy();

        assertFalse(policy.canManageQueue(group, 1L));
        assertFalse(policy.canManageQueue(group, null));

        assertTrue(policy.canEnablePlayback(group, 1L));
        assertTrue(policy.canEnablePlayback(group, 4L));
        assertFalse(policy.canEnablePlayback(group, 99L));
        assertFalse(policy.canEnablePlayback(group, null));

        assertTrue(policy.canControlPlayback(group, 2L));
        assertFalse(policy.canControlPlayback(group, 99L));
        assertFalse(policy.canControlPlayback(group, null));

        assertFalse(policy.canStartPlayback(group, Set.of()));
        assertFalse(policy.canStartPlayback(group, Set.of(1L)));
        assertFalse(policy.canStartPlayback(group, Set.of(1L, 99L)));
        assertTrue(policy.canStartPlayback(group, Set.of(1L, 3L)));
        assertTrue(policy.canStartPlayback(group, Set.of(1L, 2L, 3L, 4L)));

        assertFalse(policy.canEnablePlayback(null, 1L));
        assertFalse(policy.canControlPlayback(null, 1L));
        assertFalse(policy.canStartPlayback(null, Set.of(1L, 2L)));
    }

    @Test
    void experiencePolicyEnablesOnlyAlbumsAndPhotoConversations() {
        var policy = new MultiTuneExperienceRecordingPolicy();

        assertTrue(policy.supports(ExperienceRecordType.MEMORY_ALBUM));
        assertTrue(policy.supports(ExperienceRecordType.PHOTO_CONVERSATION));
        assertFalse(policy.supports(ExperienceRecordType.TRACK_DEDICATION));
        assertFalse(policy.supports(ExperienceRecordType.FINAL_QUEUE_PLAYLIST));
    }

    @Test
    void duoExclusiveControllersAreRegisteredOnlyInDuoTuneInstance() {
        ApplicationContextRunner controllersRunner = new ApplicationContextRunner()
                .withUserConfiguration(
                        DuoController.class,
                        MusicalMatchController.class,
                        MemoryPhotoController.class,
                        DuoDedicationController.class)
                .withBean(DuoService.class, () -> mock(DuoService.class))
                .withBean(MusicalMatchService.class, () -> mock(MusicalMatchService.class))
                .withBean(MemoryPhotoService.class, () -> mock(MemoryPhotoService.class))
                .withBean(DuoDedicationService.class, () -> mock(DuoDedicationService.class));

        controllersRunner.run(context -> {
            assertTrue(context.containsBeanDefinition("duoController"));
            assertTrue(context.containsBeanDefinition("musicalMatchController"));
            assertTrue(context.containsBeanDefinition("memoryPhotoController"));
            assertTrue(context.containsBeanDefinition("duoDedicationController"));
        });

        controllersRunner.withPropertyValues("framework.instance=multitune").run(context -> {
            assertFalse(context.containsBeanDefinition("duoController"));
            assertFalse(context.containsBeanDefinition("musicalMatchController"));
            assertFalse(context.containsBeanDefinition("memoryPhotoController"));
            assertFalse(context.containsBeanDefinition("duoDedicationController"));
        });

        controllersRunner.withPropertyValues("framework.instance=partytune").run(context -> {
            assertFalse(context.containsBeanDefinition("duoController"));
            assertFalse(context.containsBeanDefinition("musicalMatchController"));
            assertFalse(context.containsBeanDefinition("memoryPhotoController"));
            assertFalse(context.containsBeanDefinition("duoDedicationController"));
        });
    }

    private static User user(Long id, String name) {
        User user = new User();
        user.setId(id);
        user.setName(name);
        user.setProfileImageUrl("/" + name.toLowerCase());
        return user;
    }

    private static GroupParticipant participant(Long id) {
        return new GroupParticipant(id, "Member " + id, null, ParticipantRole.MEMBER);
    }
}