package br.com.duotune.service;

/** Evento emitido quando a composição de um grupo MultiTune muda (entrada ou saída de membro). */
public record MultiTuneGroupParticipantsChangedEvent(Long groupId, Long removedUserId, boolean active) {}
