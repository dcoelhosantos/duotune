package br.com.duotune.instance.partytune;

import br.com.duotune.framework.policy.ExperienceRecordingPolicy;
import br.com.duotune.framework.policy.MusicRoomPolicy;
import br.com.duotune.framework.policy.ParticipantLinkPolicy;
import br.com.duotune.port.room.RoomStatePersistence;
import br.com.duotune.repository.PartyRoomPlayedTrackRepository;
import br.com.duotune.repository.PartyRoomRepository;
import br.com.duotune.service.PartyGuestSessionService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Seleciona as regras concretas que instanciam o framework como PartyTune. */
@Configuration
@ConditionalOnProperty(name = "framework.instance", havingValue = "partytune")
public class PartyTuneInstanceConfiguration {
    @Bean
    public ParticipantLinkPolicy participantLinkPolicy(PartyRoomRepository parties,
            PartyGuestSessionService guestSessions) {
        return new PartyTuneParticipantLinkPolicy(parties, guestSessions);
    }

    @Bean
    public MusicRoomPolicy musicRoomPolicy() {
        return new PartyTuneMusicRoomPolicy();
    }

    @Bean
    public ExperienceRecordingPolicy experienceRecordingPolicy() {
        return new PartyTuneExperienceRecordingPolicy();
    }

    @Bean
    public RoomStatePersistence roomStatePersistence(PartyRoomRepository parties,
            PartyRoomPlayedTrackRepository playedTracks) {
        return new PartyTuneRoomStatePersistence(parties, playedTracks);
    }
}
