package br.com.duotune.instance.multitune;

import br.com.duotune.framework.model.ExperienceRecordType;
import br.com.duotune.framework.policy.ExperienceRecordingPolicy;
import java.util.EnumSet;
import java.util.Set;

/** O MultiTune registra um ou mais álbuns de memórias com conversa associada às fotos. */
public class MultiTuneExperienceRecordingPolicy implements ExperienceRecordingPolicy {
    private static final Set<ExperienceRecordType> SUPPORTED_TYPES = EnumSet.of(
            ExperienceRecordType.MEMORY_ALBUM,
            ExperienceRecordType.PHOTO_CONVERSATION);

    @Override
    public boolean supports(ExperienceRecordType type) {
        return SUPPORTED_TYPES.contains(type);
    }
}