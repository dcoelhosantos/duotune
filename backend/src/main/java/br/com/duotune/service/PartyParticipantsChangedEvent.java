package br.com.duotune.service;

/** Evento interno emitido quando participantes entram ou saem de uma festa ativa. */
public record PartyParticipantsChangedEvent(Long partyId) {}
