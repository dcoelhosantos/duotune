import { useEffect, useState } from "react";
import {
  FiMusic,
  FiPlus,
  FiUserPlus,
  FiGift,
  FiGlobe,
  FiArrowRight,
  FiX,
  FiPlay,
  FiHeadphones,
  FiHeart,
  FiImage,
  FiLock,
  FiUsers,
  FiRadio,
} from "react-icons/fi";
import { Link, useNavigate } from "react-router-dom";
import CreatePlaylistModal from "../components/CreatePlaylistModal";
import { playlistApi } from "../playlists/api";
import { duoApi } from "../duo/api";
import { useFrameworkInstance } from "../framework/instance";
import { getCurrentMultiTuneGroup } from "../multitune/groupApi";
import { getActiveParty } from "../partytune/partyApi";
import { useSpotify } from "../spotify/SpotifyContext";

const PlaylistCard = ({ pl, showVisibility = false, showOwner = false }) => {
  const [failedCover, setFailedCover] = useState(null);
  const isPrivate = pl.isPublic === false;
  return (
    <Link
      to={`/playlist/${pl.id}`}
      className="group block rounded-2xl border border-gray-800/70 bg-gray-950/60 p-3 transition hover:border-fuchsia-500/40 hover:bg-gray-800/60 focus-visible:outline-2 focus-visible:outline-fuchsia-400 sm:p-4"
    >
      <div className="w-full aspect-square bg-gray-800/50 rounded-md mb-4 shadow-lg overflow-hidden relative flex items-center justify-center">
        {pl.coverImageUrl && failedCover !== pl.coverImageUrl ? (
          <img
            src={pl.coverImageUrl}
            alt={`Capa de ${pl.name}`}
            loading="lazy"
            onError={() => setFailedCover(pl.coverImageUrl)}
            className="w-full h-full object-cover group-hover:scale-105 transition-transform"
          />
        ) : (
          <FiMusic
            size={40}
            className="text-gray-600 group-hover:text-fuchsia-500 transition-colors"
          />
        )}
        {showVisibility && (
          <span
            className={`absolute top-2 right-2 inline-flex items-center gap-1 rounded-full border px-2 py-0.5 text-[10px] font-semibold backdrop-blur-sm ${
              isPrivate
                ? "border-amber-400/40 bg-gray-950/85 text-amber-200"
                : "border-emerald-400/40 bg-gray-950/85 text-emerald-200"
            }`}
          >
            {isPrivate ? (
              <>
                <FiLock size={10} aria-hidden="true" /> Privada
              </>
            ) : (
              <>
                <FiGlobe size={10} aria-hidden="true" /> Pública
              </>
            )}
          </span>
        )}
      </div>
      <h3 className="font-semibold truncate" title={pl.name}>
        {pl.name}
      </h3>
      {showOwner && pl.ownerName && (
        <p className="text-xs text-fuchsia-300/90 truncate mt-1">
          Por {pl.ownerName}
        </p>
      )}
      <p className="text-xs text-gray-400 truncate mt-1">
        Criada em {new Date(pl.createdAt).toLocaleDateString("pt-BR")}
      </p>
    </Link>
  );
};

export default function Home() {
  const { features, isPartyTune, isMultiTune, resolved } =
    useFrameworkInstance();
  const storedUser = JSON.parse(localStorage.getItem("user") || "{}");
  const hasDuo =
    storedUser.duoId !== null &&
    storedUser.duoId !== undefined &&
    storedUser.duoId !== "null";

  const navigate = useNavigate();
  const { playTrack, connected, loading: spotifyLoading } = useSpotify();

  const [apiPlaylists, setApiPlaylists] = useState([]);
  const [duoPlaylists, setDuoPlaylists] = useState([]);
  const [groupPlaylists, setGroupPlaylists] = useState([]);
  const [visibilityFilter, setVisibilityFilter] = useState("all");
  const [playlistReload, setPlaylistReload] = useState(0);
  const [activeParty, setActiveParty] = useState(null);
  const [currentGroup, setCurrentGroup] = useState(null);
  const [loadingGroupPlaylists, setLoadingGroupPlaylists] = useState(true);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [showCreateModal, setShowCreateModal] = useState(false);

  const [surpriseTrack, setSurpriseTrack] = useState(null);
  const [hasPendingSurprise, setHasPendingSurprise] = useState(false);
  const [showSurpriseModal, setShowSurpriseModal] = useState(false);

  useEffect(() => {
    if (features.trackDedication && hasDuo) {
      duoApi("/dedications/pending")
        .then((data) => {
          if (data) {
            setHasPendingSurprise(true);
            setSurpriseTrack(data);

            const modalJaVisto = sessionStorage.getItem(
              `surprise_shown_${data.id}`,
            );
            if (!modalJaVisto) {
              setShowSurpriseModal(true);
            }
          }
        })
        .catch(() => {});
    }
  }, [features.trackDedication, hasDuo]);

  const handleCloseSurprise = async (play = false) => {
    sessionStorage.setItem(`surprise_shown_${surpriseTrack.id}`, "true");
    setShowSurpriseModal(false);

    if (play) {
      if (!connected) {
        navigate("/perfil");
        return;
      }

      const started = await playTrack(
        { ...surpriseTrack, id: surpriseTrack.trackSpotifyId },
        null,
        true,
      );

      if (!started) return;

      try {
        await duoApi(`/dedications/${surpriseTrack.id}/deliver`, {
          method: "POST",
        });
        setHasPendingSurprise(false); // Esconde o banner minimalista também
      } catch (e) {
        console.error("Falha ao confirmar a entrega", e);
      }
    }
  };

  const handleVisibilityFilterChange = (nextFilter) => {
    if (nextFilter === visibilityFilter) return;
    setLoading(true);
    setError("");
    setVisibilityFilter(nextFilter);
  };

  useEffect(() => {
    const controller = new AbortController();
    const query = features.publicPrivatePlaylists
      ? `?visibility=${visibilityFilter}`
      : "";

    Promise.all([
      playlistApi(query, { signal: controller.signal }),
      features.sharedPartnerPlaylists && hasDuo
        ? playlistApi("/duo/list", { signal: controller.signal }).catch(() => [])
        : Promise.resolve([]),
    ])
      .then(([myData, duoData]) => {
        if (!controller.signal.aborted) {
          setApiPlaylists(myData || []);
          setDuoPlaylists(duoData || []);
          setError("");
        }
      })
      .catch((err) => {
        if (!controller.signal.aborted && err.name !== "AbortError") {
          setError(err.message);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });

    return () => {
      controller.abort();
    };
  }, [
    features.sharedPartnerPlaylists,
    features.publicPrivatePlaylists,
    hasDuo,
    visibilityFilter,
    playlistReload,
  ]);

  useEffect(() => {
    if (!isPartyTune) return;
    let active = true;
    let controller = null;

    function loadActiveParty() {
      controller?.abort();
      controller = new AbortController();
      getActiveParty(controller.signal)
        .then((party) => {
          if (active) setActiveParty(party);
        })
        .catch(() => {});
    }

    loadActiveParty();
    window.addEventListener("party-updated", loadActiveParty);
    return () => {
      active = false;
      controller?.abort();
      window.removeEventListener("party-updated", loadActiveParty);
    };
  }, [isPartyTune]);

  useEffect(() => {
    if (!resolved || !isMultiTune) return undefined;
    let active = true;
    let controller = null;

    function loadCurrentGroup() {
      controller?.abort();
      controller = new AbortController();
      Promise.all([
        getCurrentMultiTuneGroup(controller.signal).catch(() => null),
        features.publicPrivatePlaylists
          ? playlistApi("/group/list", { signal: controller.signal }).catch(
              () => [],
            )
          : Promise.resolve([]),
      ])
        .then(([group, sharedPlaylists]) => {
          if (active) {
            setCurrentGroup(group);
            setGroupPlaylists(sharedPlaylists || []);
          }
        })
        .finally(() => {
          if (active) setLoadingGroupPlaylists(false);
        });
    }

    loadCurrentGroup();
    window.addEventListener("multitune-group-updated", loadCurrentGroup);
    return () => {
      active = false;
      controller?.abort();
      window.removeEventListener("multitune-group-updated", loadCurrentGroup);
    };
  }, [isMultiTune, resolved, features.publicPrivatePlaylists]);

  return (
    <div className="mx-auto max-w-7xl space-y-10 pb-8">
      {isPartyTune && (
        <section
          aria-labelledby="partytune-hero-title"
          className="space-y-6"
        >
          <div className="rounded-3xl border border-fuchsia-500/30 bg-gradient-to-r from-fuchsia-800/90 via-purple-900 to-gray-950 p-7 sm:p-9 shadow-xl">
            <div className="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-6">
              <div className="max-w-2xl">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="inline-flex items-center gap-2 rounded-full border border-fuchsia-400/30 bg-fuchsia-500/15 px-3 py-1 text-xs font-semibold uppercase tracking-widest text-fuchsia-200">
                    <FiRadio size={14} /> Cabine do DJ · PartyTune
                  </span>
                  {activeParty && (
                    <span className="inline-flex items-center gap-2 rounded-full border border-emerald-400/30 bg-emerald-500/15 px-3 py-1 text-xs font-semibold text-emerald-200">
                      <span className="h-1.5 w-1.5 rounded-full bg-emerald-400 animate-pulse" />
                      Festa ativa · {activeParty.joinCode}
                    </span>
                  )}
                </div>
                <h2
                  id="partytune-hero-title"
                  className="mt-4 text-2xl sm:text-3xl font-bold text-white"
                >
                  Comande o som e a energia da sua festa
                </h2>
                <p className="mt-2 text-sm sm:text-base text-purple-100/90 leading-relaxed">
                  Inicie a sala do evento, compartilhe o código de acesso com os
                  convidados sem exigir cadastro e aprove pedidos de músicas e
                  fotos da festa em tempo real.
                </p>
                {!spotifyLoading && !connected && (
                  <p className="mt-3 text-xs text-amber-200">
                    Spotify Premium desconectado.{" "}
                    <Link
                      to="/perfil"
                      className="font-semibold text-white underline hover:text-fuchsia-200"
                    >
                      Conectar conta do DJ no perfil
                    </Link>
                  </p>
                )}
              </div>
              <div className="flex flex-wrap items-center gap-3 shrink-0">
                <Link
                  to="/sala"
                  className="inline-flex items-center gap-2 rounded-full bg-white px-6 py-3 text-sm font-bold text-purple-950 shadow-md transition hover:bg-gray-100"
                >
                  <FiHeadphones size={18} />{" "}
                  {activeParty
                    ? "Voltar para a Sala da Festa"
                    : "Abrir Sala da Festa"}
                </Link>
                <Link
                  to="/festa/entrar"
                  className="inline-flex items-center gap-2 rounded-full border border-fuchsia-300/40 bg-black/25 px-5 py-3 text-sm font-semibold text-white transition hover:bg-black/40"
                >
                  <FiUsers size={18} /> Entrar em outra festa como Convidado
                </Link>
              </div>
            </div>
          </div>

          <div className="grid gap-4 md:grid-cols-2">
            <Link
              to="/sala"
              className="group rounded-2xl border border-gray-800 bg-gray-950/70 p-5 transition hover:border-fuchsia-500/40 hover:bg-gray-900"
            >
              <div className="mb-3 inline-flex h-11 w-11 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
                <FiHeadphones size={22} />
              </div>
              <h3 className="font-semibold text-white group-hover:text-fuchsia-300 transition-colors">
                Sala da Festa & Moderação
              </h3>
              <p className="mt-1.5 text-xs leading-relaxed text-gray-400">
                Controle a fila e a reprodução via Spotify Premium e aprove ou
                recuse os pedidos enviados pelos convidados.
              </p>
            </Link>

            <Link
              to="/memorias"
              className="group rounded-2xl border border-gray-800 bg-gray-950/70 p-5 transition hover:border-fuchsia-500/40 hover:bg-gray-900"
            >
              <div className="mb-3 inline-flex h-11 w-11 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
                <FiImage size={22} />
              </div>
              <h3 className="font-semibold text-white group-hover:text-fuchsia-300 transition-colors">
                Álbuns das Festas
              </h3>
              <p className="mt-1.5 text-xs leading-relaxed text-gray-400">
                Consulte os álbuns de todas as festas que você já realizou e as
                fotos aprovadas de cada evento.
              </p>
            </Link>
          </div>
        </section>
      )}

      {isMultiTune && (
        <section
          aria-labelledby="multitune-hero-title"
          className="space-y-6"
        >
          <div className="rounded-3xl border border-fuchsia-500/30 bg-gradient-to-r from-fuchsia-800/90 via-purple-900 to-gray-950 p-7 sm:p-9 shadow-xl">
            <div className="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-6">
              <div className="max-w-2xl">
                <div className="flex flex-wrap items-center gap-2">
                  <span className="inline-flex items-center gap-2 rounded-full border border-fuchsia-400/30 bg-fuchsia-500/15 px-3 py-1 text-xs font-semibold uppercase tracking-widest text-fuchsia-200">
                    <FiUsers size={14} /> Experiência em Grupo · MultiTune
                  </span>
                  {currentGroup && (
                    <span
                      className={`inline-flex items-center gap-2 rounded-full border px-3 py-1 text-xs font-semibold ${
                        currentGroup.ready
                          ? "border-emerald-400/30 bg-emerald-500/15 text-emerald-200"
                          : "border-amber-400/30 bg-amber-500/15 text-amber-200"
                      }`}
                    >
                      <span
                        className={`h-1.5 w-1.5 rounded-full ${
                          currentGroup.ready
                            ? "bg-emerald-400"
                            : "bg-amber-400 animate-pulse"
                        }`}
                      />
                      {currentGroup.ready
                        ? `Grupo ativo · ${currentGroup.name} (${currentGroup.participantsCount}/${currentGroup.maxParticipants})`
                        : `Em formação · ${currentGroup.name} (${currentGroup.participantsCount}/${currentGroup.minParticipants})`}
                    </span>
                  )}
                </div>
                <h2
                  id="multitune-hero-title"
                  className="mt-4 text-2xl sm:text-3xl font-bold text-white"
                >
                  Curta, vote e compartilhe músicas com o seu grupo
                </h2>
                <p className="mt-2 text-sm sm:text-base text-purple-100/90 leading-relaxed">
                  Reúna de 3 a 10 amigos para ouvir juntos na sala musical com
                  votação na fila, descobrir o match coletivo, explorar
                  playlists públicas e conversar nos álbuns de memórias.
                </p>
                {!spotifyLoading && !connected && (
                  <p className="mt-3 text-xs text-amber-200">
                    Spotify desconectado.{" "}
                    <Link
                      to="/perfil"
                      className="font-semibold text-white underline hover:text-fuchsia-200"
                    >
                      Conectar conta no perfil
                    </Link>
                  </p>
                )}
              </div>
              <div className="flex flex-wrap items-center gap-3 shrink-0">
                <Link
                  to="/grupo"
                  className="inline-flex items-center gap-2 rounded-full bg-white px-6 py-3 text-sm font-bold text-purple-950 shadow-md transition hover:bg-gray-100"
                >
                  <FiUsers size={18} />{" "}
                  {currentGroup ? "Gerenciar Grupo" : "Criar ou entrar em grupo"}
                </Link>
                <Link
                  to="/sala"
                  className="inline-flex items-center gap-2 rounded-full border border-fuchsia-300/40 bg-black/25 px-5 py-3 text-sm font-semibold text-white transition hover:bg-black/40"
                >
                  <FiHeadphones size={18} /> Abrir Sala Musical
                </Link>
              </div>
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Link
              to="/grupo"
              className="group rounded-2xl border border-gray-800 bg-gray-950/70 p-5 transition hover:border-fuchsia-500/40 hover:bg-gray-900"
            >
              <div className="mb-3 inline-flex h-11 w-11 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
                <FiUsers size={22} />
              </div>
              <h3 className="font-semibold text-white group-hover:text-fuchsia-300 transition-colors">
                Meu Grupo (3–10)
              </h3>
              <p className="mt-1.5 text-xs leading-relaxed text-gray-400">
                Crie um grupo com código de convite (24h) ou entre no grupo dos
                seus amigos.
              </p>
            </Link>

            <Link
              to="/sala"
              className="group rounded-2xl border border-gray-800 bg-gray-950/70 p-5 transition hover:border-fuchsia-500/40 hover:bg-gray-900"
            >
              <div className="mb-3 inline-flex h-11 w-11 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
                <FiHeadphones size={22} />
              </div>
              <h3 className="font-semibold text-white group-hover:text-fuchsia-300 transition-colors">
                Sala Musical & Votação
              </h3>
              <p className="mt-1.5 text-xs leading-relaxed text-gray-400">
                Ouçam em sincronia e decidam as próximas músicas da fila por
                votação coletiva.
              </p>
            </Link>

            <Link
              to="/match"
              className="group rounded-2xl border border-gray-800 bg-gray-950/70 p-5 transition hover:border-fuchsia-500/40 hover:bg-gray-900"
            >
              <div className="mb-3 inline-flex h-11 w-11 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
                <FiHeart size={22} />
              </div>
              <h3 className="font-semibold text-white group-hover:text-fuchsia-300 transition-colors">
                Match do Grupo
              </h3>
              <p className="mt-1.5 text-xs leading-relaxed text-gray-400">
                Compare os históricos recentes do grupo e descubra artistas e
                faixas da maioria.
              </p>
            </Link>

            <Link
              to="/memorias"
              className="group rounded-2xl border border-gray-800 bg-gray-950/70 p-5 transition hover:border-fuchsia-500/40 hover:bg-gray-900"
            >
              <div className="mb-3 inline-flex h-11 w-11 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
                <FiImage size={22} />
              </div>
              <h3 className="font-semibold text-white group-hover:text-fuchsia-300 transition-colors">
                Álbuns de Memórias
              </h3>
              <p className="mt-1.5 text-xs leading-relaxed text-gray-400">
                Reúna múltiplos álbuns de fotos do grupo e converse sobre cada
                lembrança.
              </p>
            </Link>
          </div>
        </section>
      )}

      {features.duoManagement && !hasDuo && (
        <div className="bg-gradient-to-r from-fuchsia-700 to-purple-900 rounded-2xl p-8 flex flex-col md:flex-row items-center justify-between shadow-lg border border-fuchsia-500/30">
          <div>
            <h2 className="text-2xl font-bold text-white mb-2">
              Encontre sua dupla! 🎵
            </h2>
            <p className="text-purple-200">
              Você ainda não formou o seu Duo. Convide alguém especial para
              compartilhar e mesclar sua trilha sonora.
            </p>
          </div>
          <Link
            to="/convidar"
            className="mt-6 md:mt-0 bg-white text-fuchsia-700 px-6 py-3 rounded-full font-bold hover:bg-gray-100 transition-colors flex items-center gap-2 shadow-md hover:scale-105"
          >
            <FiUserPlus size={20} /> Convidar agora
          </Link>
        </div>
      )}

      {features.trackDedication && hasPendingSurprise && (
        <div className="bg-gradient-to-r from-gray-900 to-gray-800 rounded-2xl p-6 flex flex-col sm:flex-row items-center justify-between shadow-xl border border-fuchsia-500/50">
          <div className="flex items-center gap-4 text-center sm:text-left">
            <div className="flex h-14 w-14 items-center justify-center rounded-full bg-fuchsia-500/20 text-fuchsia-400 shrink-0 mx-auto sm:mx-0">
              <FiGift size={28} />
            </div>
            <div>
              <h2 className="text-xl font-bold text-white mb-1">
                Surpresa do seu Duo!
              </h2>
              <p className="text-sm text-gray-300">
                Sua dupla programou uma música especial para o seu dia de hoje.
              </p>
            </div>
          </div>
          <Link
            to="/dedicacoes"
            className="mt-5 sm:mt-0 w-full sm:w-auto flex justify-center items-center gap-2 bg-fuchsia-600 text-white px-6 py-3 rounded-full font-bold hover:bg-fuchsia-500 transition-all hover:scale-105 shadow-md"
          >
            Abrir Dedicatórias <FiArrowRight size={18} />
          </Link>
        </div>
      )}

      <section aria-labelledby="library-title">
        <div className="flex flex-wrap items-center justify-between gap-4 mb-6">
          <div>
            <p className="mb-2 text-xs font-semibold uppercase tracking-[0.2em] text-fuchsia-400">
              {storedUser.name?.trim()
                ? `Olá, ${storedUser.name.trim().split(/\s+/)[0]}!`
                : "Seu espaço musical"}
            </p>
            <h1
              id="library-title"
              className="text-3xl font-bold tracking-tight text-white sm:text-4xl"
            >
              Biblioteca
            </h1>
            <p className="mt-3 text-sm text-gray-400">
              {isPartyTune
                ? "Seus sets, repertórios e playlists geradas ao final das festas."
                : isMultiTune
                  ? "Suas playlists públicas e privadas, além das playlists públicas compartilhadas pelo seu grupo."
                  : "Suas músicas, suas descobertas, suas playlists."}
            </p>
          </div>
          <button
            onClick={() => setShowCreateModal(true)}
            className="inline-flex items-center gap-2 rounded-xl bg-fuchsia-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-fuchsia-500 cursor-pointer"
          >
            <FiPlus size={18} /> Criar Playlist
          </button>
        </div>

        {features.publicPrivatePlaylists && (
          <div
            role="group"
            aria-label="Filtrar minhas playlists por visibilidade"
            className="mb-6 flex flex-wrap items-center gap-2"
          >
            {[
              { id: "all", label: "Todas", icon: null },
              { id: "public", label: "Públicas", icon: FiGlobe },
              { id: "private", label: "Privadas", icon: FiLock },
            ].map((option) => {
              const Icon = option.icon;
              const active = visibilityFilter === option.id;
              return (
                <button
                  key={option.id}
                  type="button"
                  aria-pressed={active}
                  onClick={() => handleVisibilityFilterChange(option.id)}
                  className={`inline-flex cursor-pointer items-center gap-1.5 rounded-full border px-4 py-1.5 text-xs font-semibold transition ${
                    active
                      ? "border-fuchsia-500 bg-fuchsia-600 text-white"
                      : "border-gray-800 bg-gray-950/70 text-gray-300 hover:border-gray-700 hover:text-white"
                  }`}
                >
                  {Icon && <Icon size={13} aria-hidden="true" />}
                  {option.label}
                </button>
              );
            })}
          </div>
        )}

        {error && <p className="text-red-400 mb-4">{error}</p>}

        {loading ? (
          <p className="text-gray-400">Carregando suas playlists...</p>
        ) : apiPlaylists.length === 0 ? (
          <p className="text-gray-500 text-sm">
            {features.publicPrivatePlaylists && visibilityFilter === "public"
              ? "Você ainda não tem nenhuma playlist pública."
              : features.publicPrivatePlaylists &&
                  visibilityFilter === "private"
                ? "Você ainda não tem nenhuma playlist privada."
                : "Você ainda não tem nenhuma playlist. Clique no botão acima para criar a primeira!"}
          </p>
        ) : (
          <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-5 xl:grid-cols-6 gap-6">
            {apiPlaylists.map((pl) => (
              <PlaylistCard
                key={pl.id}
                pl={pl}
                showVisibility={features.publicPrivatePlaylists}
              />
            ))}
          </div>
        )}
      </section>

      {features.publicPrivatePlaylists && (
        <section
          aria-labelledby="group-playlists-title"
          className="border-t border-gray-800 pt-8"
        >
          <div className="flex flex-wrap items-center justify-between gap-4 mb-6">
            <div>
              <p className="mb-2 text-xs font-semibold uppercase tracking-[0.2em] text-fuchsia-400">
                Seu Grupo
              </p>
              <h2
                id="group-playlists-title"
                className="text-2xl font-semibold tracking-tight"
              >
                Playlists Públicas do Grupo
              </h2>
              <p className="mt-2 text-sm text-gray-400">
                Explore as playlists que os outros integrantes do seu grupo
                deixaram públicas.
              </p>
            </div>
          </div>

          {loadingGroupPlaylists ? (
            <p className="text-gray-400">
              Carregando playlists públicas do grupo...
            </p>
          ) : !currentGroup ? (
            <div className="flex flex-col items-start gap-4 text-gray-400 text-sm bg-gray-900/50 p-6 rounded-xl border border-gray-800 border-dashed">
              <p>
                Você ainda não participa de um grupo MultiTune. Crie ou entre em
                um grupo (3 a 10 participantes) para explorar as playlists
                públicas dos seus amigos.
              </p>
              <Link
                to="/grupo"
                className="inline-flex items-center gap-2 font-semibold text-fuchsia-300 hover:text-fuchsia-200"
              >
                <FiUsers /> Ir para Meu Grupo
              </Link>
            </div>
          ) : !currentGroup.ready ? (
            <div className="flex flex-col items-start gap-4 text-gray-400 text-sm bg-gray-900/50 p-6 rounded-xl border border-gray-800 border-dashed">
              <p>
                Seu grupo{" "}
                <strong className="text-white">{currentGroup.name}</strong>{" "}
                ainda está em formação ({currentGroup.participantsCount}/
                {currentGroup.minParticipants}). Assim que atingir{" "}
                {currentGroup.minParticipants} integrantes, as playlists
                públicas do grupo aparecerão aqui.
              </p>
              <Link
                to="/grupo"
                className="inline-flex items-center gap-2 font-semibold text-fuchsia-300 hover:text-fuchsia-200"
              >
                <FiUsers /> Ver convite do grupo
              </Link>
            </div>
          ) : groupPlaylists.length === 0 ? (
            <div className="text-gray-400 text-sm bg-gray-900/50 p-6 rounded-xl border border-gray-800 border-dashed">
              Nenhum outro integrante do seu grupo tem playlists públicas no
              momento.
            </div>
          ) : (
            <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-5 xl:grid-cols-6 gap-6">
              {groupPlaylists.map((pl) => (
                <PlaylistCard
                  key={`group-${pl.id}`}
                  pl={pl}
                  showVisibility
                  showOwner
                />
              ))}
            </div>
          )}
        </section>
      )}

      {features.sharedPartnerPlaylists && (
        <section
          aria-labelledby="duo-playlists-title"
          className="border-t border-gray-800 pt-8"
        >
          <div className="flex flex-wrap items-center justify-between gap-4 mb-6">
            <div>
              <p className="mb-2 text-xs font-semibold uppercase tracking-[0.2em] text-fuchsia-400">
                Seu Duo
              </p>
              <h2
                id="duo-playlists-title"
                className="text-2xl font-semibold tracking-tight"
              >
                Playlists do Duo
              </h2>
              <p className="mt-2 text-sm text-gray-400">
                Explore o que a sua dupla está ouvindo.
              </p>
            </div>
          </div>

          {loading ? (
            <p className="text-gray-400">Carregando espaço compartilhado...</p>
          ) : !hasDuo ? (
            <div className="flex flex-col items-start gap-4 text-gray-500 text-sm bg-gray-900/50 p-6 rounded-xl border border-gray-800 border-dashed">
              <p>
                Você ainda não formou um Duo. Convide sua dupla para visualizar as
                playlists aqui!
              </p>
              <Link
                to="/convidar"
                className="inline-flex items-center gap-2 text-fuchsia-300 hover:text-fuchsia-200"
              >
                <FiUserPlus /> Convidar minha dupla
              </Link>
            </div>
          ) : duoPlaylists.length === 0 ? (
            <div className="text-gray-500 text-sm bg-gray-900/50 p-6 rounded-xl border border-gray-800 border-dashed">
              Seu Duo ainda não criou nenhuma playlist.
            </div>
          ) : (
            <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-5 xl:grid-cols-6 gap-6">
              {duoPlaylists.map((pl) => (
                <PlaylistCard key={`duo-${pl.id}`} pl={pl} />
              ))}
            </div>
          )}
        </section>
      )}

      {showCreateModal && (
        <CreatePlaylistModal
          onClose={() => setShowCreateModal(false)}
          onSuccess={() => {
            setShowCreateModal(false);
            setLoading(true);
            setError("");
            setPlaylistReload((value) => value + 1);
          }}
        />
      )}

      {showSurpriseModal && surpriseTrack && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4 backdrop-blur-md transition-opacity">
          <div className="relative w-full max-w-sm overflow-hidden rounded-2xl border border-fuchsia-500/30 bg-gray-900 shadow-[0_0_50px_rgba(217,70,239,0.15)] text-center">
            <button
              onClick={() => handleCloseSurprise(false)}
              className="absolute right-4 top-4 text-gray-400 hover:text-white z-10 cursor-pointer transition-colors"
            >
              <FiX size={24} />
            </button>

            <div className="bg-gradient-to-b from-fuchsia-900/40 to-transparent p-8 pt-10">
              <div className="mx-auto mb-4 flex h-16 w-16 items-center justify-center rounded-full bg-fuchsia-500/20 text-fuchsia-400">
                <FiGift size={32} />
              </div>
              <h2 className="mb-2 text-2xl font-bold text-white">
                Surpresa do seu Duo!
              </h2>
              <p className="text-sm text-gray-300">
                Sua dupla programou uma música especial para o seu dia de hoje.
              </p>
            </div>

            <div className="px-8 pb-8">
              <div className="mb-6 flex flex-col items-center gap-3">
                <div className="h-32 w-32 overflow-hidden rounded-lg shadow-lg">
                  {surpriseTrack.imageUrl ? (
                    <img
                      src={surpriseTrack.imageUrl}
                      alt="Capa da Música"
                      className="h-full w-full object-cover"
                    />
                  ) : (
                    <div className="flex h-full w-full items-center justify-center bg-gray-800">
                      <FiMusic className="text-gray-500 text-4xl" />
                    </div>
                  )}
                </div>
                <div>
                  <p className="text-lg font-bold text-white truncate w-56">
                    {surpriseTrack.title}
                  </p>
                  <p className="text-sm text-gray-400 truncate w-56">
                    {surpriseTrack.artist}
                  </p>
                </div>
              </div>

              {/* Mensagem Opcional (Recado) */}
              {surpriseTrack.message && (
                <div className="bg-gray-800/50 p-3 rounded-lg mb-6 text-sm italic text-gray-300 border-l-2 border-fuchsia-500 text-left">
                  "{surpriseTrack.message}"
                </div>
              )}

              {/* Botão Dinâmico (Conecte-se ou Ouvir) */}
              <button
                onClick={() => handleCloseSurprise(true)}
                className="flex w-full items-center justify-center gap-2 rounded-full bg-fuchsia-600 py-3 font-bold text-white hover:bg-fuchsia-500 transition-colors cursor-pointer"
              >
                {!connected ? (
                  "Conecte-se Agora"
                ) : (
                  <>
                    <FiPlay size={18} className="fill-current" /> Ouvir Agora
                  </>
                )}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
