package br.com.duotune.controller;

import br.com.duotune.framework.model.ExperienceRecordType;
import br.com.duotune.framework.policy.ExperienceRecordingPolicy;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Expõe para o frontend qual instância do framework está ativa no backend
 * (configurada via propriedade {@code framework.instance} no application.properties)
 * e quais registros de experiência estão habilitados pela política ativa.
 */
@RestController
@RequestMapping("/api/v1/framework")
public class FrameworkInstanceController {
    private final String instanceId;
    private final ExperienceRecordingPolicy recordingPolicy;

    public FrameworkInstanceController(
            @Value("${framework.instance:duotune}") String instanceId,
            ExperienceRecordingPolicy recordingPolicy) {
        this.instanceId = instanceId == null ? "duotune" : instanceId.trim().toLowerCase(Locale.ROOT);
        this.recordingPolicy = recordingPolicy;
    }

    @GetMapping("/instance")
    public InstanceInfo currentInstance() {
        List<String> supportedRecords = Arrays.stream(ExperienceRecordType.values())
                .filter(recordingPolicy::supports)
                .map(Enum::name)
                .toList();
        return new InstanceInfo(instanceId, supportedRecords);
    }

    public record InstanceInfo(String instance, List<String> supportedExperienceRecords) {}
}
