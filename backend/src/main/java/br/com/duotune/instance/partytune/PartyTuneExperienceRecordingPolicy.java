package br.com.duotune.instance.partytune;

import br.com.duotune.framework.model.ExperienceRecordType;
import br.com.duotune.framework.policy.ExperienceRecordingPolicy;
import java.util.EnumSet;
import java.util.Set;

/** O PartyTune registra fotos da festa e a playlist final da fila. */
public class PartyTuneExperienceRecordingPolicy implements ExperienceRecordingPolicy {
    private static final Set<ExperienceRecordType> SUPPORTED_TYPES = EnumSet.of(
            ExperienceRecordType.MEMORY_ALBUM,
            ExperienceRecordType.FINAL_QUEUE_PLAYLIST);

    @Override
    public boolean supports(ExperienceRecordType type) {
        return SUPPORTED_TYPES.contains(type);
    }
}
