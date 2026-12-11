package br.com.duotune.instance.multitune;

import br.com.duotune.framework.policy.ExperienceRecordingPolicy;
import br.com.duotune.framework.policy.MusicRoomPolicy;
import br.com.duotune.framework.policy.ParticipantLinkPolicy;
import br.com.duotune.repository.MultiTuneGroupRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Seleciona as regras concretas que instanciam o framework como MultiTune. */
@Configuration
@ConditionalOnProperty(name = "framework.instance", havingValue = "multitune")
public class MultiTuneInstanceConfiguration {
    @Bean
    public ParticipantLinkPolicy participantLinkPolicy(MultiTuneGroupRepository groups) {
        return new MultiTuneParticipantLinkPolicy(groups);
    }

    @Bean
    public MusicRoomPolicy musicRoomPolicy() {
        return new MultiTuneMusicRoomPolicy();
    }

    @Bean
    public ExperienceRecordingPolicy experienceRecordingPolicy() {
        return new MultiTuneExperienceRecordingPolicy();
    }
}