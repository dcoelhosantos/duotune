import DuoEmptyState from "../components/DuoEmptyState";
import DuoPageHeading from "../components/DuoPageHeading";
import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import {
  FiArrowRight,
  FiCheck,
  FiCopy,
  FiDisc,
  FiHeadphones,
  FiLock,
  FiLogOut,
  FiMessageCircle,
  FiMusic,
  FiPause,
  FiPlay,
  FiPlayCircle,
  FiPower,
  FiRefreshCw,
  FiSend,
  FiSkipForward,
  FiUsers,
  FiWifi,
  FiX,
} from "react-icons/fi";
import { useFrameworkInstance } from "../framework/instance";
import MultiTuneVotingPanel from "../multitune/MultiTuneVotingPanel";
import ClosePartyModal from "../partytune/ClosePartyModal";
import DjModerationPanel from "../partytune/DjModerationPanel";
import DjPhotoModerationPanel from "../partytune/DjPhotoModerationPanel";
import PartyGuestsModal from "../partytune/PartyGuestsModal";
import {
  closeParty,
  createParty,
  getActiveParty,
} from "../partytune/partyApi";
import RoomQueue from "../room/RoomQueue";
import { useRoom } from "../room/RoomContext";
import { useSpotify } from "../spotify/SpotifyContext";

const MAX_INLINE_PARTY_GUESTS = 3;

function formatClock(ms) {
  if (!Number.isFinite(ms) || ms <= 0) return "0:00";
  const totalSeconds = Math.floor(ms / 1000);
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = String(totalSeconds % 60).padStart(2, "0");
  return `${minutes}:${seconds}`;
}

const labels = {
  loading: "Preparando sua sala",
  idle: "Você está fora da sala",
  connecting: "Conectando...",
  connected: "Conectado à sala",
  reconnecting: "Reconectando...",
  error: "Sem conexão",
};

function Avatar({ member, online }) {
  return (
    <div className="relative shrink-0">
      <div className="flex h-11 w-11 items-center justify-center overflow-hidden rounded-full border border-gray-700 bg-gray-800 text-sm font-semibold text-fuchsia-200">
        {member.profileImageUrl ? (
          <img
            src={member.profileImageUrl}
            alt=""
            className="h-full w-full object-cover"
          />
        ) : (
          member.name?.trim().slice(0, 1).toUpperCase() || "?"
        )}
      </div>
      <span
        className={`absolute bottom-0 right-0 h-3 w-3 rounded-full border-2 border-gray-950 ${online ? "bg-emerald-400" : "bg-gray-600"}`}
      />
    </div>
  );
}

function MusicRoomHeading() {
  const { brand, isPartyTune, isMultiTune } = useFrameworkInstance();
  return (
    <DuoPageHeading
      eyebrow={
        isPartyTune
          ? "Cabine do DJ & Convidados"
          : isMultiTune
            ? "Sala coletiva do grupo"
            : "Seu espaço a dois"
      }
      title={brand.roomLabel}
      description={
        isPartyTune
          ? "Comande a fila oficial, o player e os pedidos enviados pelos convidados da festa."
          : isMultiTune
            ? "Ouçam juntos em sincronia e decidam as próximas músicas da fila por votação."
            : "A conversa de vocês também faz parte da trilha sonora."
      }
    />
  );
}

export default function MusicRoom() {
  const { isPartyTune, isMultiTune, resolved } = useFrameworkInstance();
  const { connected: spotifyConnected, loading: spotifyLoading } = useSpotify();
  const storedUser = JSON.parse(localStorage.getItem("user") || "{}");
  const {
    info,
    snapshot,
    status,
    error,
    joined,
    join,
    leave,
    reload,
    prepareAudio,
    send,
    track,
    position,
    audioReady,
    bothReady,
    readyCount,
    enableAudio,
    needsAudioAction,
    playbackError,
    playbackBusy,
    control,
  } = useRoom();
  const [draft, setDraft] = useState("");
  const [sending, setSending] = useState(false);
  const [sendError, setSendError] = useState("");
  const [hasUnread, setHasUnread] = useState(false);
  const [activeParty, setActiveParty] = useState(null);
  const [partyLoading, setPartyLoading] = useState(false);
  const [partyBusy, setPartyBusy] = useState(false);
  const [partyError, setPartyError] = useState("");
  const [showCloseModal, setShowCloseModal] = useState(false);
  const [showGuestsModal, setShowGuestsModal] = useState(false);
  const [closeError, setCloseError] = useState("");
  const [closedSummary, setClosedSummary] = useState(null);
  const [copiedCode, setCopiedCode] = useState(false);
  const retryMessage = useRef(null);
  const chatRef = useRef(null);
  const inputRef = useRef(null);
  const followChat = useRef(true);
  const retriedUnpairedRef = useRef(false);
  const active = status === "connected";
  const connecting = ["loading", "connecting", "reconnecting"].includes(status);
  const messages = snapshot?.messages;
  const onlineIds = snapshot?.onlineUserIds || [];
  const onlineCount = onlineIds.length;
  const readyIds = (snapshot?.readyUsers || []).map((user) => user.userId);
  const memberCount = info?.members?.length || 0;
  const partyDjMember = isPartyTune
    ? info?.members.find((member) => member.id === info.currentUserId) || null
    : null;
  const partyGuestMembers = isPartyTune
    ? (info?.members || []).filter((member) => !member.id)
    : [];
  const visiblePartyGuests = partyGuestMembers.slice(0, MAX_INLINE_PARTY_GUESTS);
  const hiddenPartyGuestCount = Math.max(
    0,
    partyGuestMembers.length - visiblePartyGuests.length,
  );
  const isPlaying = active && !!snapshot?.playback?.playing;
  const statusLabel =
    status === "unpaired"
      ? isPartyTune
        ? "Cabine em espera"
        : isMultiTune
          ? "Grupo não ativo"
          : "Duo não formado"
      : labels[status];

  const playbackRevision = snapshot?.playback?.revision;

  useEffect(() => {
    if (!resolved || !isPartyTune) return;
    let mounted = true;
    const controller = new AbortController();
    getActiveParty(controller.signal)
      .then((party) => {
        if (mounted) {
          setActiveParty(party);
          setPartyError("");
        }
      })
      .catch((err) => {
        if (mounted && err.name !== "AbortError") {
          setPartyError(err.message);
        }
      })
      .finally(() => {
        if (mounted) setPartyLoading(false);
      });
    return () => {
      mounted = false;
      controller.abort();
    };
  }, [resolved, isPartyTune, playbackRevision]);

  async function handleStartParty() {
    if (partyBusy) return;
    prepareAudio();
    setPartyBusy(true);
    setPartyError("");
    setClosedSummary(null);
    try {
      const created = await createParty();
      setActiveParty(created);
      window.dispatchEvent(
        new CustomEvent("party-updated", { detail: { autoJoin: true } }),
      );
    } catch (err) {
      setPartyError(err.message);
    } finally {
      setPartyBusy(false);
    }
  }

  async function handleOpenCloseModal() {
    setCloseError("");
    try {
      const latest = await getActiveParty();
      if (latest) {
        setActiveParty(latest);
      }
    } catch {
      // Mantém os dados atuais caso a atualização silenciosa falhe.
    }
    setShowCloseModal(true);
  }

  async function handleConfirmCloseParty(playlistName) {
    if (partyBusy) return;
    setPartyBusy(true);
    setCloseError("");
    try {
      const result = await closeParty(playlistName);
      leave();
      setShowCloseModal(false);
      setActiveParty(null);
      setClosedSummary(result);
      window.dispatchEvent(
        new CustomEvent("party-updated", { detail: { autoJoin: false } }),
      );
    } catch (err) {
      setCloseError(err.message);
    } finally {
      setPartyBusy(false);
    }
  }

  async function handleCopyCode(code) {
    try {
      await navigator.clipboard.writeText(code);
      setCopiedCode(true);
      setTimeout(() => setCopiedCode(false), 2000);
    } catch {
      // Ignora erro caso clipboard esteja bloqueado no navegador.
    }
  }

  useEffect(() => {
    if (retriedUnpairedRef.current) return;
    if (status === "unpaired" && !isPartyTune) {
      retriedUnpairedRef.current = true;
      reload();
    }
  }, [status, isPartyTune, reload]);

  useEffect(() => {
    if (followChat.current && chatRef.current)
      chatRef.current.scrollTop = chatRef.current.scrollHeight;
  }, [messages]);

  async function submit(event) {
    event.preventDefault();
    const text = draft.trim();
    if (!text || sending || !active) return;
    inputRef.current?.focus();
    setSending(true);
    setSendError("");
    if (retryMessage.current?.text !== text)
      retryMessage.current = { text, id: crypto.randomUUID() };
    try {
      await send(text, retryMessage.current.id);
      setDraft("");
      retryMessage.current = null;
      followChat.current = true;
      if (chatRef.current)
        chatRef.current.scrollTop = chatRef.current.scrollHeight;
    } catch (err) {
      if (err.name !== "AbortError") setSendError(err.message);
    } finally {
      setSending(false);
    }
  }

  if (status === "unpaired" && !isPartyTune)
    return (
      <div className="mx-auto max-w-5xl space-y-6 pb-10">
        <MusicRoomHeading />
        {isMultiTune ? (
          <section className="rounded-3xl border border-gray-800 bg-gray-950 px-6 py-14 text-center text-white">
            <div className="mx-auto mb-5 flex h-16 w-16 items-center justify-center rounded-2xl bg-fuchsia-500/10 text-fuchsia-400">
              <FiHeadphones size={36} aria-hidden="true" />
            </div>
            <h2 className="text-2xl font-bold">
              Uma sala coletiva para o seu grupo
            </h2>
            <p className="mx-auto mt-3 max-w-lg leading-relaxed text-gray-400">
              Forme ou associe-se a um grupo MultiTune ativo (de 3 a 10
              participantes) para ouvir músicas em sincronia e votar nas
              próximas faixas da fila.
            </p>
            <div className="mt-7 flex flex-wrap justify-center gap-3">
              <Link
                to="/grupo"
                className="inline-flex items-center gap-2 rounded-xl bg-fuchsia-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-fuchsia-500"
              >
                <FiUsers size={18} aria-hidden="true" /> Ir para Meu Grupo
              </Link>
              <button
                type="button"
                onClick={reload}
                className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-gray-700 bg-gray-900 px-5 py-3 text-sm font-semibold text-gray-200 transition hover:border-gray-500 hover:text-white"
              >
                <FiRefreshCw size={16} aria-hidden="true" /> Verificar novamente
              </button>
            </div>
          </section>
        ) : (
          <DuoEmptyState
            icon={<FiHeadphones size={36} />}
            title="Uma sala feita para dois"
            description="Forme seu Duo para ter um espaço para conversar e compartilhar música com alguém especial."
          />
        )}
      </div>
    );

  return (
    <div className="mx-auto max-w-7xl space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-4">
        <MusicRoomHeading />
        <div className="flex flex-wrap items-center gap-3">
          <span
            role="status"
            className={`inline-flex items-center gap-2 rounded-full border px-3 py-2 text-xs ${active ? "border-emerald-500/20 bg-emerald-500/10 text-emerald-300" : "border-gray-700 bg-gray-800 text-gray-300"}`}
          >
            <span
              className={`h-1.5 w-1.5 rounded-full ${active ? "bg-emerald-400" : connecting ? "animate-pulse bg-amber-300" : "bg-gray-500"}`}
            />
            {statusLabel}
          </span>
          {!isPartyTune &&
            (joined ? (
              <button
                onClick={leave}
                className="inline-flex cursor-pointer transition-colors items-center gap-2 rounded-xl border border-gray-700 px-4 py-2.5 text-sm text-gray-300 hover:border-gray-500 hover:text-white"
              >
                <FiLogOut /> Sair da sala
              </button>
            ) : (
              status !== "unpaired" && (
                <button
                  onClick={join}
                  disabled={connecting}
                  className="inline-flex cursor-pointer transition-colors items-center gap-2 rounded-xl bg-fuchsia-600 px-4 py-2.5 text-sm font-semibold hover:bg-fuchsia-500 disabled:cursor-wait disabled:opacity-50"
                >
                  {status === "error" ? <FiRefreshCw /> : <FiHeadphones />}
                  {connecting
                    ? "Aguarde..."
                    : status === "error"
                      ? "Tentar novamente"
                      : "Entrar na sala"}
                </button>
              )
            ))}
          {isPartyTune && activeParty && status === "error" && (
            <button
              type="button"
              onClick={join}
              className="inline-flex cursor-pointer transition-colors items-center gap-2 rounded-xl bg-fuchsia-600 px-4 py-2.5 text-sm font-semibold hover:bg-fuchsia-500"
            >
              <FiRefreshCw /> Reconectar
            </button>
          )}
          {isPartyTune &&
            (activeParty ? (
              <button
                type="button"
                onClick={() => void handleOpenCloseModal()}
                disabled={partyBusy}
                className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-red-500/40 bg-red-500/10 px-4 py-2.5 text-sm font-semibold text-red-200 transition-colors hover:bg-red-500/20 disabled:cursor-not-allowed disabled:opacity-50"
              >
                <FiPower /> Encerrar festa
              </button>
            ) : (
              <button
                type="button"
                onClick={() => void handleStartParty()}
                disabled={partyBusy || partyLoading}
                className="inline-flex cursor-pointer items-center gap-2 rounded-xl bg-fuchsia-600 px-4 py-2.5 text-sm font-semibold text-white transition-colors hover:bg-fuchsia-500 disabled:cursor-not-allowed disabled:opacity-50"
              >
                <FiPlayCircle /> {partyBusy ? "Iniciando..." : "Iniciar festa"}
              </button>
            ))}
        </div>
      </header>

      {isPartyTune && partyError && (
        <p
          role="alert"
          className="rounded-xl border border-red-500/30 bg-red-500/10 px-4 py-3 text-sm text-red-300"
        >
          {partyError}
        </p>
      )}

      {isPartyTune && closedSummary && (
        <section
          role="status"
          className="relative flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-emerald-500/30 bg-emerald-500/10 p-5 text-white"
        >
          <div className="flex items-start gap-4">
            <span className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl bg-emerald-500/20 text-emerald-300">
              <FiDisc size={24} />
            </span>
            <div>
              <h2 className="text-base font-bold text-emerald-200">
                {closedSummary.finalPlaylist
                  ? "Festa encerrada e playlist salva na sua Biblioteca!"
                  : `Festa ${closedSummary.party?.joinCode} encerrada`}
              </h2>
              {closedSummary.finalPlaylist ? (
                <p className="mt-1 text-sm text-gray-200">
                  <strong className="text-white">
                    {closedSummary.finalPlaylist.name}
                  </strong>{" "}
                  ·{" "}
                  {closedSummary.playedTracksCount === 1
                    ? "1 música tocada salva"
                    : `${closedSummary.playedTracksCount} músicas tocadas salvas`}
                </p>
              ) : (
                <p className="mt-1 text-sm text-gray-300">
                  Nenhuma música chegou a ser reproduzida durante a festa, então
                  nenhuma playlist foi criada.
                </p>
              )}
              <p className="mt-1 text-sm text-gray-300">
                {closedSummary.approvedPhotosCount === 1
                  ? "1 foto aprovada foi guardada no álbum da festa."
                  : `${closedSummary.approvedPhotosCount ?? 0} fotos aprovadas foram guardadas no álbum da festa.`}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <Link
              to="/memorias"
              className="inline-flex items-center gap-2 rounded-xl bg-fuchsia-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-fuchsia-500"
            >
              Abrir álbum da festa <FiArrowRight />
            </Link>
            {closedSummary.finalPlaylist && (
              <Link
                to={`/playlist/${closedSummary.finalPlaylist.id}`}
                className="inline-flex items-center gap-2 rounded-xl bg-fuchsia-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-fuchsia-500"
              >
                Abrir playlist <FiArrowRight />
              </Link>
            )}
            <Link
              to="/"
              className="inline-flex items-center gap-2 rounded-xl border border-gray-700 bg-gray-900/70 px-4 py-2.5 text-sm font-medium text-gray-200 transition hover:bg-gray-800"
            >
              Ir para Biblioteca
            </Link>
            <button
              type="button"
              onClick={() => setClosedSummary(null)}
              aria-label="Fechar aviso"
              className="cursor-pointer rounded-lg p-2 text-gray-400 transition hover:bg-gray-800 hover:text-white"
            >
              <FiX size={16} />
            </button>
          </div>
        </section>
      )}

      {error && (!isPartyTune || activeParty) && (
        <p
          role="alert"
          className="rounded-xl border border-amber-500/20 bg-amber-500/10 px-4 py-3 text-sm text-amber-200"
        >
          {error}
        </p>
      )}

      <div className="grid items-start gap-6 xl:grid-cols-[minmax(0,1fr)_minmax(320px,380px)]">
        <div className="min-w-0 space-y-5">
          <section
            aria-label={
              isPartyTune
                ? "Participantes da Festa"
                : isMultiTune
                  ? "Participantes do Grupo"
                  : "Participantes do Duo"
            }
            className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-gray-800 bg-gray-950/60 px-5 py-4"
          >
            {isMultiTune && info && (
              <div className="flex w-full flex-wrap items-center justify-between gap-2 border-b border-gray-800/80 pb-3 text-xs">
                <span className="inline-flex items-center gap-1.5 font-semibold text-gray-200">
                  <FiUsers size={14} className="text-fuchsia-400" />
                  Grupo · {memberCount} participantes
                </span>
                <div className="flex flex-wrap items-center gap-2 text-gray-400">
                  <span>
                    {onlineCount} de {memberCount} na sala
                  </span>
                  <span>·</span>
                  <span
                    className={
                      bothReady ? "text-emerald-300" : "text-gray-400"
                    }
                  >
                    {readyCount === 1
                      ? "1 player pronto"
                      : `${readyCount} players prontos`}
                  </span>
                </div>
              </div>
            )}
            <div className="flex flex-wrap items-center gap-5">
              {isPartyTune && info ? (
                <>
                  {partyDjMember && (
                    <div className="flex min-w-0 items-center gap-3">
                      <Avatar
                        member={partyDjMember}
                        online={onlineIds.includes(partyDjMember.id)}
                      />
                      <div>
                        <p className="max-w-40 truncate text-sm font-semibold">
                          {partyDjMember.name.split(" ")[0]} (você)
                        </p>
                        <p
                          className={`mt-0.5 text-xs ${onlineIds.includes(partyDjMember.id) ? "text-emerald-400" : "text-gray-500"}`}
                        >
                          {onlineIds.includes(partyDjMember.id)
                            ? "DJ na sala"
                            : connecting
                              ? "Conectando..."
                              : "Fora da sala"}
                        </p>
                      </div>
                    </div>
                  )}
                  {visiblePartyGuests.map((guest, index) => (
                    <div
                      key={`${guest.name}-${index}`}
                      className="flex min-w-0 items-center gap-3"
                    >
                      <Avatar member={guest} online={true} />
                      <div>
                        <p className="max-w-36 truncate text-sm font-semibold">
                          {guest.name.split(" ")[0]}
                        </p>
                        <p className="mt-0.5 text-xs text-emerald-400">
                          Convidado na festa
                        </p>
                      </div>
                    </div>
                  ))}
                  {partyGuestMembers.length === 0 ? (
                    <span className="text-xs text-gray-500">
                      Nenhum convidado na festa ainda
                    </span>
                  ) : (
                    <button
                      type="button"
                      onClick={() => setShowGuestsModal(true)}
                      className="inline-flex cursor-pointer items-center gap-1.5 rounded-xl border border-gray-700 bg-gray-900 px-3 py-2 text-xs font-medium text-gray-200 transition hover:border-fuchsia-500/50 hover:text-white"
                    >
                      <FiUsers size={13} className="text-fuchsia-400" />
                      {hiddenPartyGuestCount > 0
                        ? `+${hiddenPartyGuestCount} · Ver todos (${partyGuestMembers.length})`
                        : `Ver convidados (${partyGuestMembers.length})`}
                    </button>
                  )}
                </>
              ) : (
                info?.members.map((member, index) => {
                  const memberOnline = member.id
                    ? onlineIds.includes(member.id)
                    : true;
                  const memberReady =
                    isMultiTune && member.id && readyIds.includes(member.id);
                  return (
                    <div
                      key={member.id ?? `${member.name}-${index}`}
                      className="flex min-w-0 items-center gap-3"
                    >
                      <Avatar member={member} online={memberOnline} />
                      <div>
                        <p className="max-w-40 truncate text-sm font-semibold">
                          {member.id === info.currentUserId
                            ? `${member.name.split(" ")[0]} (você)`
                            : member.name.split(" ")[0]}
                        </p>
                        <p
                          className={`mt-0.5 text-xs ${memberReady ? "text-fuchsia-300" : memberOnline ? "text-emerald-400" : "text-gray-500"}`}
                        >
                          {!member.id
                            ? "Convidado na festa"
                            : memberReady
                              ? "Player pronto"
                              : memberOnline
                                ? "Na sala"
                                : snapshot
                                  ? "Fora da sala"
                                  : "Presença indisponível"}
                        </p>
                      </div>
                    </div>
                  );
                })
              )}
              {!info &&
                (isPartyTune ? (
                  <div className="flex flex-wrap items-center justify-between gap-4 w-full">
                    <div className="flex items-center gap-3">
                      <Avatar
                        member={{
                          name: storedUser.name || "DJ",
                          profileImageUrl: storedUser.profileImageUrl,
                        }}
                        online={true}
                      />
                      <div>
                        <p className="text-sm font-semibold text-white">
                          {(storedUser.name || "DJ").split(" ")[0]} (DJ)
                        </p>
                        <p className="mt-0.5 text-xs text-fuchsia-300">
                          Host da festa · Convidados entram via código
                        </p>
                      </div>
                    </div>
                    <span className="rounded-xl border border-dashed border-fuchsia-500/30 bg-fuchsia-500/10 px-3 py-1.5 text-xs text-fuchsia-200">
                      Clique em &ldquo;Iniciar festa&rdquo; para gerar o código
                    </span>
                  </div>
                ) : (
                  <p className="text-sm text-gray-400">
                    {isMultiTune
                      ? "Carregando seu grupo..."
                      : "Carregando seu Duo..."}
                  </p>
                ))}
            </div>
            {isPartyTune && activeParty && (
              <div className="flex flex-wrap items-center gap-2">
                <span className="inline-flex items-center gap-2 rounded-xl border border-fuchsia-500/30 bg-fuchsia-500/10 px-3 py-1.5 text-xs font-semibold text-fuchsia-200">
                  Código: {activeParty.joinCode}
                  <button
                    type="button"
                    onClick={() => void handleCopyCode(activeParty.joinCode)}
                    aria-label="Copiar código da festa"
                    className="cursor-pointer rounded p-0.5 text-fuchsia-300 transition hover:text-white"
                  >
                    {copiedCode ? <FiCheck size={14} /> : <FiCopy size={14} />}
                  </button>
                </span>
                <span className="inline-flex items-center gap-1.5 rounded-xl border border-gray-800 bg-gray-900 px-3 py-1.5 text-xs text-gray-300">
                  <FiDisc size={13} className="text-fuchsia-400" />
                  {activeParty.playedTracksCount === 1
                    ? "1 música tocada"
                    : `${activeParty.playedTracksCount ?? 0} músicas tocadas`}
                </span>
              </div>
            )}
          </section>

          <section className="relative overflow-hidden rounded-3xl border border-fuchsia-500/15 bg-gradient-to-br from-purple-950 via-gray-950 to-gray-950 px-6 pb-8 pt-6 text-center">
            <div className="flex items-center justify-between text-xs text-purple-200/70">
              <span className="inline-flex items-center gap-2">
                <FiHeadphones />{" "}
                {isPartyTune
                  ? "Som oficial da festa"
                  : isMultiTune
                    ? "Som coletivo do grupo"
                    : "O som de vocês"}
              </span>
              <span className="inline-flex items-center gap-1.5">
                <FiLock />{" "}
                {isPartyTune
                  ? "Controle do DJ"
                  : isMultiTune
                    ? "Votação na fila"
                    : "Sala privada"}
              </span>
            </div>
            <div
              className="relative mx-auto mb-7 mt-9 flex h-44 w-44 items-center justify-center rounded-full border border-white/10 bg-gray-950 shadow-[0_0_70px_rgba(192,38,211,0.16)] sm:h-52 sm:w-52"
              aria-hidden="true"
            >
              <div className="absolute inset-3 rounded-full border border-white/5" />
              <div className="absolute inset-6 rounded-full border border-white/5" />
              <div className="absolute inset-9 rounded-full border border-white/5" />
              <div
                className="flex h-20 w-20 items-center justify-center rounded-full bg-gradient-to-br from-fuchsia-500 to-purple-800 shadow-lg motion-safe:animate-[spin_12s_linear_infinite]"
                style={{
                  animationPlayState:
                    snapshot?.playback?.playing && active
                      ? "running"
                      : "paused",
                }}
              >
                {track?.imageUrl ? (
                  <img
                    src={track.imageUrl}
                    alt={track.title}
                    className="h-full w-full rounded-full object-cover"
                  />
                ) : (
                  <FiMusic size={30} />
                )}
              </div>
            </div>
            {(isPartyTune || isMultiTune) && active && track && (
              <span
                className={`mb-3 inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-medium ${
                  isPlaying
                    ? "border-emerald-500/30 bg-emerald-500/10 text-emerald-300"
                    : "border-gray-700 bg-gray-900/80 text-gray-300"
                }`}
              >
                <span
                  className={`h-1.5 w-1.5 rounded-full ${isPlaying ? "animate-pulse bg-emerald-400" : "bg-gray-500"}`}
                />
                {isPlaying ? "Tocando agora" : "Pausada"}
              </span>
            )}
            <h2 className="text-xl font-semibold sm:text-2xl">
              {track?.title ||
                (isPartyTune
                  ? "A pista está pronta para o próximo som"
                  : isMultiTune
                    ? "Votem na próxima música do grupo"
                    : "Toda boa trilha começa com vocês")}
            </h2>
            {(isPartyTune || isMultiTune) && track?.artist && (
              <p className="mt-1 text-sm font-medium text-fuchsia-200/80">
                {track.artist}
              </p>
            )}
            {(isPartyTune || isMultiTune) && active && track ? (
              <div className="mt-5 flex flex-col items-center gap-3">
                <div className="flex items-center justify-center gap-3">
                  <button
                    type="button"
                    disabled={!bothReady || playbackBusy}
                    onClick={() => control(isPlaying ? "PAUSE" : "PLAY")}
                    aria-label={isPlaying ? "Pausar música" : "Reproduzir música"}
                    className="inline-flex h-12 w-12 cursor-pointer items-center justify-center rounded-full bg-white text-gray-950 shadow-lg transition hover:bg-fuchsia-200 disabled:cursor-not-allowed disabled:opacity-40"
                  >
                    {isPlaying ? (
                      <FiPause size={20} />
                    ) : (
                      <FiPlay size={20} className="ml-0.5" />
                    )}
                  </button>
                  <button
                    type="button"
                    disabled={!bothReady || playbackBusy}
                    onClick={() => control("NEXT")}
                    aria-label="Próxima música da fila"
                    className="inline-flex h-11 w-11 cursor-pointer items-center justify-center rounded-full border border-white/15 bg-white/5 text-white transition hover:bg-white/15 disabled:cursor-not-allowed disabled:opacity-40"
                  >
                    <FiSkipForward size={18} />
                  </button>
                </div>
                <p className="text-xs tabular-nums text-gray-400">
                  {formatClock(position)} / {formatClock(track.durationMs)}
                </p>
              </div>
            ) : (
              <p className="mx-auto mt-3 max-w-sm text-sm leading-relaxed text-gray-400">
                {active
                  ? isPartyTune
                    ? "Sua sala da festa está aberta. Adicione músicas ou playlists na fila abaixo para começar."
                    : isMultiTune
                      ? "A sala do grupo está aberta. Sugira músicas na votação abaixo e use o chat para combinar com a galera."
                      : "Sua sala está aberta. Use o chat para trocar ideias e combinar a próxima música."
                  : isPartyTune
                    ? activeParty
                      ? connecting
                        ? "Conectando à cabine da festa para liberar a fila e o player..."
                        : "A conexão com a cabine foi interrompida. Reconecte para continuar comandando a festa."
                      : "Inicie a festa para abrir a cabine, gerar o código dos convidados e comandar a fila."
                    : isMultiTune
                      ? "Entre na sala para ouvir músicas em sincronia e votar com o seu grupo."
                      : "Entre na sala e encontre seu Duo em um espaço só de vocês."}
              </p>
            )}
            {!active &&
              !connecting &&
              status !== "unpaired" &&
              (!isPartyTune || (activeParty && status === "error")) && (
                <button
                  onClick={join}
                  className="mt-6 inline-flex cursor-pointer items-center gap-2 rounded-full bg-white px-6 py-3 text-sm font-bold text-purple-950 transition hover:bg-purple-100"
                >
                  <FiHeadphones />{" "}
                  {isPartyTune ? "Reconectar à cabine" : "Vamos nos conectar"}
                </button>
              )}
            {active && (
              <p className="mt-6 inline-flex items-center gap-2 text-sm text-fuchsia-300">
                <FiWifi />
                {isPartyTune
                  ? "Cabine da festa online"
                  : isMultiTune
                    ? onlineCount >= 2
                      ? `${onlineCount} de ${memberCount} participantes estão na sala`
                      : "Esperando mais participantes do grupo entrarem"
                    : onlineCount === 2
                      ? "Vocês dois estão por aqui"
                      : "Esperando seu Duo entrar"}
              </p>
            )}
            <div className="mx-auto mt-8 max-w-md rounded-xl border border-white/5 bg-white/[0.03] p-3 text-xs leading-relaxed text-gray-400">
              {isPartyTune ? (
                spotifyConnected ? (
                  <p className="text-emerald-300 font-medium">
                    Spotify do DJ conectado e pronto para a sala da festa.
                  </p>
                ) : (
                  <p>
                    A reprodução fica disponível quando o DJ conectar sua conta
                    Spotify Premium.
                  </p>
                )
              ) : isMultiTune ? (
                bothReady ? (
                  `${readyCount} players estão prontos. Usem o player para ouvir juntos em sincronia.`
                ) : (
                  `A reprodução fica disponível quando pelo menos 2 participantes estiverem na sala com Spotify Premium conectado (${readyCount}/2 prontos).`
                )
              ) : bothReady ? (
                "Os dois players estão prontos. Usem o player abaixo para ouvir juntos."
              ) : (
                "A reprodução fica disponível quando os dois estiverem na sala com suas contas Spotify Premium conectadas."
              )}
              {active && needsAudioAction && (
                <button
                  onClick={enableAudio}
                  className="mt-3 block w-full cursor-pointer rounded-lg bg-fuchsia-600 px-4 py-2 text-sm font-semibold text-white"
                >
                  Tentar ativar áudio
                </button>
              )}
              {audioReady && (
                <p className="mt-2 text-emerald-300">Seu player está pronto</p>
              )}
              {playbackError && (
                <p role="alert" className="mt-3 text-red-300">
                  {playbackError}
                </p>
              )}
              {(!isPartyTune || (!spotifyConnected && !spotifyLoading)) && (
                <Link
                  to="/perfil"
                  className="mt-3 block text-fuchsia-300 hover:underline"
                >
                  {isPartyTune
                    ? "Conectar Spotify do DJ"
                    : "Gerenciar conexão com Spotify"}
                </Link>
              )}
            </div>
          </section>

          <RoomQueue />
          {isMultiTune && (
            <MultiTuneVotingPanel active={active} onlineCount={onlineCount} />
          )}
        </div>

        {isPartyTune ? (
          <div className="space-y-4">
            <DjModerationPanel
              key={`tracks-${activeParty?.id ?? "none"}`}
              activeParty={activeParty}
            />
            <DjPhotoModerationPanel
              key={`photos-${activeParty?.id ?? "none"}`}
              activeParty={activeParty}
            />
          </div>
        ) : (
        <section
          aria-label={isMultiTune ? "Chat do Grupo" : "Chat do Duo"}
          className="flex h-[34rem] min-w-0 flex-col overflow-hidden rounded-2xl border border-gray-800 bg-gray-950 xl:sticky xl:top-0 xl:h-[clamp(32rem,100cqh,42rem)]"
        >
          <header className="flex items-center justify-between shrink-0 border-b border-gray-800 px-4 py-3">
            <div className="flex items-center gap-3">
              <span className="rounded-xl bg-fuchsia-500/10 p-2.5 text-fuchsia-400">
                <FiMessageCircle size={20} />
              </span>
              <div>
                <h2 className="font-semibold">
                  {isMultiTune ? "Conversa do Grupo" : "Conversa do Duo"}
                </h2>
                <p className="mt-0.5 text-xs text-gray-500">
                  {active
                    ? `${onlineCount} de ${isMultiTune ? memberCount : 2} na sala`
                    : isMultiTune
                      ? "Um espaço para o grupo"
                      : "Um espaço para vocês"}
                </p>
              </div>
            </div>
            <FiLock size={14} className="text-gray-600" />
          </header>
          <div
            ref={chatRef}
            role="log"
            aria-label="Mensagens da conversa"
            aria-live="polite"
            onScroll={(event) => {
              const element = event.currentTarget;
              followChat.current =
                element.scrollHeight -
                  element.scrollTop -
                  element.clientHeight <
                80;
              if (followChat.current) setHasUnread(false);
              else setHasUnread(true);
            }}
            className="min-h-0 flex-1 space-y-4 overflow-y-auto px-4 py-3"
          >
            {!messages?.length ? (
              <div className="flex h-full flex-col items-center justify-center px-5 text-center">
                <div className="mb-5 flex h-16 w-16 items-center justify-center rounded-2xl border border-gray-800 bg-gray-900 text-gray-500">
                  <FiMessageCircle size={28} />
                </div>
                <h3 className="text-sm font-medium text-gray-200">
                  {active ? "Dê o primeiro oi" : "A conversa começa aqui"}
                </h3>
                <p className="mt-2 text-xs leading-relaxed text-gray-500">
                  {active
                    ? isMultiTune
                      ? "Combine a próxima música, comente os votos ou mande um oi para a galera."
                      : "Um pedido de música, uma lembrança ou só um “saudade”. Esse espaço é de vocês."
                    : isMultiTune
                      ? "Entre na sala para conversar com o grupo em tempo real."
                      : "Entre na sala para conversar com seu Duo em tempo real."}
                </p>
              </div>
            ) : (
              messages.map((message) => {
                const mine = message.senderId === info?.currentUserId;
                return (
                  <div
                    key={message.id}
                    className={`flex ${mine ? "justify-end" : "justify-start"}`}
                  >
                    <div
                      className={`max-w-[88%] rounded-2xl px-3 py-2 ${mine ? "rounded-br-sm bg-fuchsia-700/80" : "rounded-bl-sm bg-gray-800"}`}
                    >
                      {!mine && (
                        <p className="mb-1 text-xs font-medium text-fuchsia-300">
                          {message.senderName}
                        </p>
                      )}
                      <div className="flex items-end gap-3">
                        <p className="min-w-0 flex-1 whitespace-pre-wrap break-words text-sm leading-relaxed [overflow-wrap:anywhere]">
                          {message.text}
                        </p>
                        <div
                          className={`flex shrink-0 items-center gap-1 pb-0.5 text-[10px] ${mine ? "text-fuchsia-200" : "text-gray-500"}`}
                        >
                          <time dateTime={message.sentAt}>
                            {new Date(message.sentAt).toLocaleTimeString(
                              "pt-BR",
                              { hour: "2-digit", minute: "2-digit" },
                            )}
                          </time>
                          {mine && <FiCheck aria-label="Mensagem enviada" />}
                        </div>
                      </div>
                    </div>
                  </div>
                );
              })
            )}
          </div>
          {hasUnread && (
            <button
              className="py-2 text-xs text-fuchsia-300 hover:text-white"
              onClick={() => {
                followChat.current = true;
                chatRef.current.scrollTop = chatRef.current.scrollHeight;
                setHasUnread(false);
              }}
            >
              Ir para as últimas mensagens ↓
            </button>
          )}
          <form
            onSubmit={submit}
            className="shrink-0 border-t border-gray-800 p-3"
          >
            {sendError && (
              <p
                role="alert"
                className="mb-3 text-xs leading-relaxed text-red-300"
              >
                {sendError}
              </p>
            )}
            <div
              aria-label="Emojis rápidos"
              className="mb-3 flex flex-wrap gap-2"
            >
              {[
                ["❤️", "Amor"],
                ["😍", "Apaixonado"],
                ["😂", "Rindo"],
                ["🎶", "Música"],
                ["🔥", "Fogo"],
                ["👏", "Palmas"],
              ].map(([emoji, label]) => (
                <button
                  key={emoji}
                  type="button"
                  aria-label={`Adicionar emoji: ${label}`}
                  disabled={
                    !active || sending || draft.length + emoji.length > 800
                  }
                  onClick={() => {
                    setDraft((value) => value + emoji);
                    inputRef.current?.focus();
                  }}
                  className="rounded-lg border border-gray-800 px-2.5 py-1.5 text-lg hover:border-fuchsia-500 hover:bg-gray-800 disabled:opacity-30"
                >
                  {emoji}
                </button>
              ))}
            </div>
            <label htmlFor="room-message" className="sr-only">
              {isMultiTune ? "Mensagem para o grupo" : "Mensagem para seu Duo"}
            </label>
            <div className="flex items-end gap-2 rounded-xl border border-gray-700 bg-gray-900 p-2 focus-within:border-fuchsia-500/70">
              <textarea
                ref={inputRef}
                id="room-message"
                rows={1}
                maxLength={800}
                value={draft}
                disabled={!active}
                readOnly={sending}
                onChange={(event) => {
                  setDraft(event.target.value);
                  setSendError("");
                }}
                onKeyDown={(event) => {
                  if (
                    event.key === "Enter" &&
                    !event.shiftKey &&
                    !event.nativeEvent.isComposing
                  ) {
                    event.preventDefault();
                    event.currentTarget.form.requestSubmit();
                  }
                }}
                placeholder={
                  active
                    ? isMultiTune
                      ? "Escreva algo para o grupo..."
                      : "Escreva algo para seu Duo..."
                    : "Entre na sala para conversar"
                }
                className="min-w-0 flex-1 resize-none bg-transparent p-1 text-sm text-gray-100 outline-none placeholder:text-gray-600 disabled:cursor-not-allowed"
              />
              <button
                type="submit"
                disabled={!active || sending || !draft.trim()}
                aria-label={sending ? "Enviando mensagem" : "Enviar mensagem"}
                className="rounded-lg bg-fuchsia-600 p-3 text-white hover:bg-fuchsia-500 disabled:cursor-not-allowed disabled:bg-gray-800 disabled:text-gray-600"
              >
                <FiSend size={17} />
              </button>
            </div>
            <div className="mt-2 flex justify-between gap-2 text-[10px] text-gray-600">
              <span>Enter envia · Shift + Enter pula linha</span>
              <span>{draft.length}/800</span>
            </div>
            <p className="mt-3 text-center text-[10px] leading-relaxed text-gray-600">
              Conversa temporária · últimas 30 mensagens
            </p>
          </form>
        </section>
        )}
      </div>

      {isPartyTune && showCloseModal && activeParty && (
        <ClosePartyModal
          party={activeParty}
          closing={partyBusy}
          error={closeError}
          onClose={() => {
            if (!partyBusy) setShowCloseModal(false);
          }}
          onConfirm={(playlistName) => void handleConfirmCloseParty(playlistName)}
        />
      )}

      {isPartyTune && showGuestsModal && activeParty && (
        <PartyGuestsModal
          dj={partyDjMember}
          djOnline={Boolean(partyDjMember && onlineIds.includes(partyDjMember.id))}
          guests={partyGuestMembers}
          joinCode={activeParty.joinCode}
          onClose={() => setShowGuestsModal(false)}
        />
      )}
    </div>
  );
}
