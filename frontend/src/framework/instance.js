import { useEffect, useSyncExternalStore } from "react";

/**
 * ============================================================================
 * CONFIGURAÇÃO E SELEÇÃO DE INSTÂNCIA DO FRAMEWORK NO FRONTEND
 * ============================================================================
 *
 * Como trocar entre as aplicações (DuoTune, PartyTune e MultiTune):
 *
 * 1. FORMA AUTOMÁTICA (RECOMENDADA - Backend + Frontend juntos):
 *    Altere a propriedade `framework.instance` no arquivo do backend:
 *    `backend/src/main/resources/application.properties`
 *      - `framework.instance=multitune` -> Abre como MultiTune
 *      - `framework.instance=partytune` -> Abre como PartyTune
 *      - `framework.instance=duotune`   -> Abre como DuoTune
 *    O frontend consulta automaticamente o endpoint `GET /api/v1/framework/instance`
 *    e sincroniza toda a interface e as rotas com a instância ativa no backend.
 *
 * 2. FORMA MANUAL NO FRONTEND (Sem precisar do backend rodando):
 *    - Defina `VITE_FRAMEWORK_INSTANCE=duotune`, `partytune` ou `multitune`
 *      no arquivo `.env` da pasta `frontend/`, OU
 *    - Altere a constante `FALLBACK_INSTANCE` logo abaixo para `"duotune"`,
 *      `"partytune"` ou `"multitune"`.
 * ============================================================================
 */
const FALLBACK_INSTANCE = "multitune";
const STORAGE_KEY = "framework.activeInstance";

const INSTANCES = {
  duotune: {
    id: "duotune",
    isDuoTune: true,
    isPartyTune: false,
    isMultiTune: false,
    brand: {
      name: "DuoTune",
      prefix: "Duo",
      suffix: "Tune",
      shortInitial: "D",
      tagline: "Música é melhor em dupla.",
      loginSubtitle: "Bem-vindo de volta! <3",
      loginDescription:
        "Conecte-se, compartilhe, descubra e viva a música de um jeito único com quem você ama.",
      registerSubtitle: "Junte-se ao DuoTune",
      registerDescription:
        "Crie sua conta e comece a compartilhar sua trilha sonora.",
      sectionTitle: "Seu Duo",
      groupLabel: "Seu Duo",
      roomLabel: "Sala Musical",
      matchLabel: "Match Musical",
      albumLabel: "Álbum de Memórias",
    },
    features: {
      musicalMatch: true,
      playlistFusion: true,
      trackDedication: true,
      duoManagement: true,
      groupManagement: false,
      sharedPartnerPlaylists: true,
      publicPrivatePlaylists: false,
      memoryAlbum: true,
      finalQueuePlaylist: false,
      guestAccess: false,
    },
  },
  partytune: {
    id: "partytune",
    isDuoTune: false,
    isPartyTune: true,
    isMultiTune: false,
    brand: {
      name: "PartyTune",
      prefix: "Party",
      suffix: "Tune",
      shortInitial: "P",
      tagline: "A trilha sonora da festa no seu comando.",
      loginSubtitle: "Painel do DJ · Entre para comandar a festa",
      loginDescription:
        "Crie a sala do seu evento, compartilhe o código com os convidados e gerencie pedidos de músicas e fotos da festa.",
      registerSubtitle: "Crie sua conta de DJ no PartyTune",
      registerDescription:
        "Cadastre-se como DJ para abrir salas de festa, moderar sugestões dos convidados e salvar a playlist oficial do evento.",
      sectionTitle: "Sua Festa",
      groupLabel: "Sua Festa",
      roomLabel: "Sala da Festa",
      matchLabel: "Match Musical",
      albumLabel: "Álbum da Festa",
    },
    features: {
      musicalMatch: false,
      playlistFusion: false,
      trackDedication: false,
      duoManagement: false,
      groupManagement: false,
      sharedPartnerPlaylists: false,
      publicPrivatePlaylists: false,
      memoryAlbum: true,
      finalQueuePlaylist: true,
      guestAccess: true,
    },
  },
  multitune: {
    id: "multitune",
    isDuoTune: false,
    isPartyTune: false,
    isMultiTune: true,
    brand: {
      name: "MultiTune",
      prefix: "Multi",
      suffix: "Tune",
      shortInitial: "M",
      tagline: "Música é melhor em grupo.",
      loginSubtitle: "Entre no seu grupo MultiTune",
      loginDescription:
        "Reúna de 3 a 10 amigos para curtir a sala musical com votação na fila, descobrir o match coletivo, compartilhar playlists públicas e guardar álbuns com conversas.",
      registerSubtitle: "Junte-se ao MultiTune",
      registerDescription:
        "Crie sua conta para formar grupos de 3 a 10 participantes e viver experiências musicais colaborativas.",
      sectionTitle: "Seu Grupo",
      groupLabel: "Meu Grupo",
      roomLabel: "Sala Musical",
      matchLabel: "Match do Grupo",
      albumLabel: "Álbuns de Memórias",
    },
    features: {
      musicalMatch: true,
      playlistFusion: false,
      trackDedication: false,
      duoManagement: false,
      groupManagement: true,
      sharedPartnerPlaylists: false,
      publicPrivatePlaylists: true,
      memoryAlbum: true,
      finalQueuePlaylist: false,
      guestAccess: false,
    },
  },
};

const envInstanceKey = import.meta.env.VITE_FRAMEWORK_INSTANCE
  ?.trim()
  .toLowerCase();

function resolveInitialInstanceKey() {
  if (envInstanceKey && INSTANCES[envInstanceKey]) {
    return envInstanceKey;
  }
  try {
    const cached = localStorage.getItem(STORAGE_KEY)?.trim().toLowerCase();
    if (cached && INSTANCES[cached]) {
      return cached;
    }
  } catch {
    // Ignora erro caso localStorage esteja indisponível.
  }
  return FALLBACK_INSTANCE;
}

const hasExplicitEnv = Boolean(envInstanceKey && INSTANCES[envInstanceKey]);
let activeKey = resolveInitialInstanceKey();
let instanceResolved = hasExplicitEnv;
let currentSnapshot = { ...INSTANCES[activeKey], resolved: instanceResolved };
const listeners = new Set();

function updateInstanceState(nextKey, nextResolved) {
  const normalized = nextKey?.trim().toLowerCase();
  const resolvedKey =
    normalized && INSTANCES[normalized] ? normalized : activeKey;
  const resolvedFlag =
    typeof nextResolved === "boolean" ? nextResolved : instanceResolved;
  if (resolvedKey === activeKey && resolvedFlag === instanceResolved) {
    return;
  }
  activeKey = resolvedKey;
  instanceResolved = resolvedFlag;
  currentSnapshot = { ...INSTANCES[activeKey], resolved: instanceResolved };
  try {
    localStorage.setItem(STORAGE_KEY, activeKey);
  } catch {
    // Ignora erro caso localStorage esteja indisponível.
  }
  listeners.forEach((listener) => listener());
}

function subscribe(listener) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

function getSnapshot() {
  return currentSnapshot;
}

let syncStarted = false;

/**
 * Consulta o backend (/api/v1/framework/instance) para descobrir qual instância
 * está configurada no application.properties, a menos que VITE_FRAMEWORK_INSTANCE
 * tenha sido fixada manualmente no ambiente do Vite.
 */
export function syncFrameworkInstanceWithBackend() {
  if (hasExplicitEnv) {
    return;
  }
  if (syncStarted) return;
  syncStarted = true;

  fetch("/api/v1/framework/instance")
    .then((response) => (response.ok ? response.json() : null))
    .then((data) => {
      updateInstanceState(data?.instance, true);
    })
    .catch(() => {
      // Se o backend estiver offline, mantém a instância de fallback (FALLBACK_INSTANCE).
      updateInstanceState(activeKey, true);
    });
}

/**
 * Hook React para componentes que precisam reagir automaticamente caso o backend
 * informe uma instância diferente da inicial.
 */
export function useFrameworkInstance() {
  const instance = useSyncExternalStore(subscribe, getSnapshot, getSnapshot);

  useEffect(() => {
    syncFrameworkInstanceWithBackend();
  }, []);

  return instance;
}

/**
 * Proxy que reflete sempre a instância ativa atual (`duotune`, `partytune` ou `multitune`),
 * permitindo leitura direta (`frameworkInstance.brand`, `frameworkInstance.features`).
 */
export const frameworkInstance = new Proxy(INSTANCES[FALLBACK_INSTANCE], {
  get(_target, prop) {
    return INSTANCES[activeKey][prop];
  },
});
