package br.com.duotune.model.enums;

public enum MultiTuneGroupStatus {
    /** Grupo criado com 1 ou 2 participantes, aguardando atingir o mínimo de 3. */
    FORMING,
    /** Grupo ativo com 3 a 10 participantes, apto para sala musical, match e álbuns. */
    ACTIVE,
    /** Grupo encerrado após a saída de todos os participantes. */
    CLOSED
}
