import { useCallback, useEffect, useRef, useState } from "react";
import {
  FiCheck,
  FiCheckCircle,
  FiInbox,
  FiMusic,
  FiPlus,
  FiRefreshCw,
  FiSearch,
  FiThumbsDown,
  FiThumbsUp,
  FiUsers,
  FiX,
} from "react-icons/fi";
import { roomApi } from "../room/api";
import { useRoom } from "../room/RoomContext";
import { spotifyApi } from "../spotify/api";
import {
  castTrackVote,
  listTrackProposals,
  proposeTrack,
} from "./votingApi";

const MAX_QUEUE_SIZE = 99;

function formatDuration(ms) {
  if (!Number.isFinite(ms) || ms <= 0) return "";
  const totalSeconds = Math.floor(ms / 1000);
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = String(totalSeconds % 60).padStart(2, "0");
  return `${minutes}:${seconds}`;
}

function formatTime(isoValue) {
  if (!isoValue) return "";
  const date = new Date(isoValue);
  if (Number.isNaN(date.getTime())) return "";
  return date.toLocaleTimeString("pt-BR", {
    hour: "2-digit",
    minute: "2-digit",
  });
}

export default function MultiTuneVotingPanel({ active, onlineCount }) {
  const { snapshot, updateSnapshot } = useRoom();
  const [proposals, setProposals] = useState([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [tab, setTab] = useState("pending");
  const [query, setQuery] = useState("");
  const [results, setResults] = useState([]);
  const [searchedTerm, setSearchedTerm] = useState("");
  const [searching, setSearching] = useState(false);
  const [searchError, setSearchError] = useState("");
  const [proposingTrackId, setProposingTrackId] = useState(null);
  const [votingIds, setVotingIds] = useState(() => new Set());
  const [error, setError] = useState("");
  const [feedback, setFeedback] = useState(null);

  const pollAbortRef = useRef(null);
  const searchAbortRef = useRef(null);
  const searchContainerRef = useRef(null);
  const feedbackTimerRef = useRef(null);

  const requiredVotes = Math.max(2, Math.floor(onlineCount / 2) + 1);
  const queueFull = (snapshot?.queue?.length || 0) >= MAX_QUEUE_SIZE;

  const pendingProposals = proposals.filter((item) => item.status === "PENDING");
  const historyProposals = proposals.filter((item) => item.status !== "PENDING");
  const pendingTrackIds = new Set(pendingProposals.map((item) => item.trackId));
  const visibleProposals =
    tab === "pending" ? pendingProposals : historyProposals;

  const showFeedback = useCallback((type, message) => {
    clearTimeout(feedbackTimerRef.current);
    setFeedback({ type, message });
    feedbackTimerRef.current = setTimeout(() => {
      setFeedback(null);
    }, 4500);
  }, []);

  const dismissSearch = useCallback(() => {
    searchAbortRef.current?.abort();
    setResults([]);
    setSearchedTerm("");
    setSearchError("");
    setSearching(false);
  }, []);

  const loadProposals = useCallback(async ({ force = false } = {}) => {
    if (!force && document.visibilityState === "hidden") return;

    const controller = new AbortController();
    pollAbortRef.current?.abort();
    pollAbortRef.current = controller;

    try {
      const items = await listTrackProposals(null, controller.signal);
      if (controller.signal.aborted) return;
      setProposals(Array.isArray(items) ? items : []);
      setError("");
    } catch (err) {
      if (controller.signal.aborted || err.name === "AbortError") return;
      setError(err.message || "Não foi possível carregar as votações da sala.");
    } finally {
      if (pollAbortRef.current === controller) {
        pollAbortRef.current = null;
        setLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    const initialTimer = setTimeout(() => {
      void loadProposals({ force: true });
    }, 0);
    const timer = setInterval(() => {
      void loadProposals();
    }, 4000);
    const onVisibility = () => {
      if (document.visibilityState === "visible") {
        void loadProposals({ force: true });
      }
    };
    document.addEventListener("visibilitychange", onVisibility);

    return () => {
      clearTimeout(initialTimer);
      clearInterval(timer);
      clearTimeout(feedbackTimerRef.current);
      document.removeEventListener("visibilitychange", onVisibility);
      pollAbortRef.current?.abort();
      searchAbortRef.current?.abort();
    };
  }, [loadProposals, onlineCount]);

  useEffect(() => {
    function handleOutside(event) {
      if (!searchContainerRef.current?.contains(event.target)) {
        dismissSearch();
      }
    }
    function handleEscape(event) {
      if (event.key === "Escape") dismissSearch();
    }
    document.addEventListener("pointerdown", handleOutside);
    document.addEventListener("keydown", handleEscape);
    return () => {
      document.removeEventListener("pointerdown", handleOutside);
      document.removeEventListener("keydown", handleEscape);
    };
  }, [dismissSearch]);

  async function handleManualRefresh() {
    if (refreshing) return;
    setRefreshing(true);
    try {
      await loadProposals({ force: true });
    } finally {
      setRefreshing(false);
    }
  }

  async function handleSearch(event) {
    event.preventDefault();
    const term = query.trim();
    if (!term || searching) return;

    const controller = new AbortController();
    searchAbortRef.current?.abort();
    searchAbortRef.current = controller;
    setSearching(true);
    setSearchError("");

    try {
      const tracks = await spotifyApi(
        `search?q=${encodeURIComponent(term)}`,
        { signal: controller.signal },
      );
      if (!controller.signal.aborted) {
        setResults(Array.isArray(tracks) ? tracks : []);
        setSearchedTerm(term);
      }
    } catch (err) {
      if (!controller.signal.aborted && err.name !== "AbortError") {
        setSearchError(err.message || "Não foi possível buscar músicas.");
      }
    } finally {
      if (searchAbortRef.current === controller) {
        setSearching(false);
      }
    }
  }

  async function handlePropose(track) {
    if (!active || proposingTrackId || pendingTrackIds.has(track.id)) return;

    pollAbortRef.current?.abort();
    setProposingTrackId(track.id);
    setError("");
    setSearchError("");

    try {
      const created = await proposeTrack(track.id);
      setProposals((previous) => [
        created,
        ...previous.filter((item) => item.id !== created.id),
      ]);
      setTab("pending");
      setQuery("");
      dismissSearch();
      showFeedback(
        "info",
        `"${created.title}" entrou em votação! Seu voto a favor já foi registrado.`,
      );
    } catch (err) {
      setError(err.message || "Não foi possível enviar sua sugestão.");
      if (err.code === "TRACK_PROPOSAL_ALREADY_PENDING") {
        void loadProposals({ force: true });
      }
    } finally {
      setProposingTrackId(null);
    }
  }

  async function handleVote(proposal, choice) {
    if (!active || votingIds.has(proposal.id) || proposal.myVote) return;

    pollAbortRef.current?.abort();
    setError("");
    setVotingIds((previous) => {
      const next = new Set(previous);
      next.add(proposal.id);
      return next;
    });

    try {
      const updated = await castTrackVote(proposal.id, choice);
      setProposals((previous) =>
        previous.map((item) => (item.id === updated.id ? updated : item)),
      );

      if (updated.status === "APPROVED") {
        showFeedback(
          "approved",
          `"${updated.title}" foi aprovada e adicionada à fila do grupo!`,
        );
        void roomApi("")
          .then((roomInfo) => {
            if (roomInfo?.state) updateSnapshot(roomInfo.state);
          })
          .catch(() => {});
      } else if (updated.status === "REJECTED") {
        showFeedback(
          "rejected",
          `"${updated.title}" foi recusada na votação do grupo.`,
        );
      } else {
        showFeedback(
          "info",
          choice === "APPROVE"
            ? `Voto a favor registrado em "${updated.title}".`
            : `Voto contra registrado em "${updated.title}".`,
        );
      }
    } catch (err) {
      setError(err.message || "Não foi possível registrar seu voto.");
      if (
        err.code === "TRACK_PROPOSAL_ALREADY_RESOLVED" ||
        err.code === "TRACK_VOTE_ALREADY_CAST"
      ) {
        void loadProposals({ force: true });
      }
    } finally {
      setVotingIds((previous) => {
        const next = new Set(previous);
        next.delete(proposal.id);
        return next;
      });
    }
  }

  return (
    <section
      aria-label="Votação da fila do grupo"
      className="rounded-2xl border border-gray-800 bg-gray-950/60 p-5"
    >
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <FiThumbsUp className="text-fuchsia-400" aria-hidden="true" />
          <h2 className="text-sm font-semibold text-white">Votação da fila</h2>
        </div>
        <div className="flex flex-wrap items-center gap-2 text-xs">
          <span className="inline-flex items-center gap-1.5 rounded-full border border-gray-800 bg-gray-900 px-3 py-1 text-gray-300">
            <FiUsers size={12} className="text-fuchsia-400" />
            {onlineCount === 1
              ? "1 online na sala"
              : `${onlineCount} online na sala`}
          </span>
          <span className="inline-flex items-center gap-1.5 rounded-full border border-fuchsia-500/30 bg-fuchsia-500/10 px-3 py-1 font-medium text-fuchsia-200">
            <FiCheckCircle size={12} />
            Quórum: {requiredVotes} votos
          </span>
          <button
            type="button"
            onClick={() => void handleManualRefresh()}
            disabled={refreshing}
            aria-label="Atualizar votações da fila"
            className="inline-flex cursor-pointer items-center justify-center rounded-lg border border-gray-800 bg-gray-900 p-1.5 text-gray-300 transition hover:border-gray-700 hover:text-white disabled:opacity-40"
          >
            <FiRefreshCw
              size={13}
              className={refreshing ? "animate-spin" : ""}
            />
          </button>
        </div>
      </div>

      <p className="mt-2.5 text-xs leading-relaxed text-gray-400">
        {active
          ? `Maioria simples dos participantes online (mínimo de 2 votos — hoje ${requiredVotes} votos para aprovar). Cada integrante vota uma única vez por música.`
          : "Entre na sala musical para sugerir faixas e votar nas próximas músicas da fila."}
      </p>

      <div ref={searchContainerRef} className="mt-4">
        <form onSubmit={handleSearch} className="flex gap-2">
          <input
            aria-label="Buscar música para sugerir na votação"
            value={query}
            disabled={!active}
            onChange={(event) => {
              setQuery(event.target.value);
              dismissSearch();
            }}
            placeholder={
              active
                ? "Buscar música ou artista para colocar em votação..."
                : "Entre na sala para sugerir músicas..."
            }
            maxLength={200}
            className="min-w-0 flex-1 rounded-xl border border-gray-700 bg-gray-900 px-3 py-2 text-sm text-white outline-none placeholder:text-gray-500 focus:border-fuchsia-500 disabled:cursor-not-allowed disabled:opacity-50"
          />
          <button
            type="submit"
            disabled={!active || searching || !query.trim()}
            aria-label="Buscar músicas para votação"
            className="cursor-pointer rounded-xl bg-fuchsia-600 p-3 text-white transition hover:bg-fuchsia-500 disabled:cursor-not-allowed disabled:opacity-40"
          >
            <FiSearch />
          </button>
        </form>

        {searchError && (
          <p role="alert" className="mt-2.5 text-xs text-red-300">
            {searchError}
          </p>
        )}

        {!searching && searchedTerm && results.length === 0 && !searchError && (
          <p className="mt-2.5 text-xs text-gray-400">
            Nenhuma música encontrada para &ldquo;{searchedTerm}&rdquo;.
          </p>
        )}

        {results.length > 0 && (
          <div className="mt-3 max-h-60 space-y-2 overflow-y-auto rounded-xl border border-gray-800 bg-gray-900 p-3">
            <p className="text-xs text-gray-400">
              Resultados para &ldquo;{searchedTerm}&rdquo;
            </p>
            {results.map((track) => {
              const alreadyPending = pendingTrackIds.has(track.id);
              const busy = proposingTrackId === track.id;
              return (
                <div
                  key={track.id}
                  className="flex items-center gap-3 rounded-lg p-1.5 hover:bg-gray-800/60"
                >
                  {track.imageUrl ? (
                    <img
                      src={track.imageUrl}
                      alt=""
                      className="h-10 w-10 rounded object-cover"
                    />
                  ) : (
                    <div className="flex h-10 w-10 items-center justify-center rounded bg-gray-800 text-gray-500">
                      <FiMusic size={16} />
                    </div>
                  )}
                  <div className="min-w-0 flex-1">
                    <p className="truncate text-sm font-medium text-white">
                      {track.title}
                    </p>
                    <p className="truncate text-xs text-gray-400">
                      {track.artist}
                    </p>
                  </div>
                  {alreadyPending ? (
                    <span className="shrink-0 rounded-full border border-fuchsia-500/30 bg-fuchsia-500/10 px-2.5 py-1 text-[11px] font-medium text-fuchsia-200">
                      Em votação
                    </span>
                  ) : (
                    <button
                      type="button"
                      disabled={!active || Boolean(proposingTrackId)}
                      onClick={() => void handlePropose(track)}
                      className="inline-flex shrink-0 cursor-pointer items-center gap-1 rounded-lg bg-fuchsia-600/90 px-3 py-1.5 text-xs font-semibold text-white transition hover:bg-fuchsia-500 disabled:cursor-not-allowed disabled:opacity-40"
                    >
                      <FiPlus size={14} />
                      {busy ? "Enviando..." : "Sugerir"}
                    </button>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </div>

      {feedback && (
        <p
          role="status"
          className={`mt-4 rounded-xl border px-3.5 py-2.5 text-xs ${
            feedback.type === "approved"
              ? "border-emerald-500/30 bg-emerald-500/10 text-emerald-200"
              : feedback.type === "rejected"
                ? "border-red-500/30 bg-red-500/10 text-red-200"
                : "border-fuchsia-500/30 bg-fuchsia-500/10 text-fuchsia-200"
          }`}
        >
          {feedback.message}
        </p>
      )}

      {error && (
        <p
          role="alert"
          className="mt-4 rounded-xl border border-red-500/30 bg-red-500/10 px-3.5 py-2.5 text-xs text-red-200"
        >
          {error}
        </p>
      )}

      {queueFull && pendingProposals.length > 0 && (
        <p className="mt-3 rounded-xl border border-amber-500/30 bg-amber-500/10 px-3.5 py-2 text-xs text-amber-200">
          A fila atingiu o limite de 99 músicas. Aguarde uma faixa terminar para
          aprovar novas músicas.
        </p>
      )}

      <div
        role="tablist"
        aria-label="Filtrar propostas de votação"
        className="mt-5 flex items-center gap-2 border-b border-gray-800 pb-3"
      >
        <button
          type="button"
          role="tab"
          aria-selected={tab === "pending"}
          onClick={() => setTab("pending")}
          className={`cursor-pointer rounded-full px-3.5 py-1.5 text-xs font-semibold transition ${
            tab === "pending"
              ? "bg-fuchsia-600 text-white"
              : "bg-gray-900 text-gray-400 hover:text-white"
          }`}
        >
          Em votação ({pendingProposals.length})
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === "history"}
          onClick={() => setTab("history")}
          className={`cursor-pointer rounded-full px-3.5 py-1.5 text-xs font-semibold transition ${
            tab === "history"
              ? "bg-fuchsia-600 text-white"
              : "bg-gray-900 text-gray-400 hover:text-white"
          }`}
        >
          Histórico ({historyProposals.length})
        </button>
      </div>

      <div className="mt-4">
        {loading ? (
          <p className="py-6 text-center text-xs text-gray-400">
            Carregando votações da sala...
          </p>
        ) : visibleProposals.length === 0 ? (
          <div className="flex flex-col items-center justify-center rounded-xl border border-dashed border-gray-800 px-4 py-8 text-center">
            <FiInbox size={24} className="mb-2 text-gray-600" />
            <p className="text-sm font-medium text-gray-300">
              {tab === "pending"
                ? "Nenhuma música em votação no momento"
                : "Nenhuma votação encerrada ainda"}
            </p>
            <p className="mt-1 text-xs text-gray-500">
              {tab === "pending"
                ? "Busque uma faixa acima para abrir a primeira votação do grupo."
                : "Músicas aprovadas ou recusadas aparecerão aqui."}
            </p>
          </div>
        ) : (
          <ul className="max-h-96 space-y-3 overflow-y-auto pr-1">
            {visibleProposals.map((item) => {
              const duration = formatDuration(item.durationMs);
              const targetVotes = item.requiredVotes || requiredVotes;
              const progressPercent = Math.min(
                100,
                Math.round((item.approveCount / targetVotes) * 100),
              );
              const isVoting = votingIds.has(item.id);
              const isPending = item.status === "PENDING";

              return (
                <li
                  key={item.id}
                  className="rounded-xl border border-gray-800 bg-gray-900/60 p-3.5"
                >
                  <div className="flex items-start gap-3">
                    {item.imageUrl ? (
                      <img
                        src={item.imageUrl}
                        alt=""
                        className="h-12 w-12 shrink-0 rounded-lg object-cover"
                      />
                    ) : (
                      <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-lg bg-gray-800 text-gray-500">
                        <FiMusic size={18} />
                      </div>
                    )}
                    <div className="min-w-0 flex-1">
                      <div className="flex flex-wrap items-start justify-between gap-2">
                        <div className="min-w-0">
                          <p className="truncate text-sm font-semibold text-white">
                            {item.title}
                          </p>
                          <p className="truncate text-xs text-gray-400">
                            {item.artist}
                            {duration ? ` · ${duration}` : ""}
                          </p>
                        </div>
                        {!isPending && (
                          <span
                            className={`inline-flex shrink-0 items-center gap-1 rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${
                              item.status === "APPROVED"
                                ? "border-emerald-500/30 bg-emerald-500/10 text-emerald-300"
                                : "border-red-500/30 bg-red-500/10 text-red-300"
                            }`}
                          >
                            {item.status === "APPROVED" ? (
                              <>
                                <FiCheck size={11} /> Aprovada
                              </>
                            ) : (
                              <>
                                <FiX size={11} /> Recusada
                              </>
                            )}
                          </span>
                        )}
                      </div>
                      <p className="mt-1 text-[11px] text-gray-500">
                        Sugerida por{" "}
                        <span className="text-gray-300">
                          {item.proposedByName}
                        </span>
                        {item.createdAt ? ` · ${formatTime(item.createdAt)}` : ""}
                      </p>
                    </div>
                  </div>

                  {isPending && (
                    <div className="mt-3">
                      <div className="mb-1.5 flex items-center justify-between text-[11px]">
                        <span className="text-emerald-300">
                          {item.approveCount} de {targetVotes} votos a favor
                        </span>
                        <span className="text-gray-400">
                          {item.rejectCount} contra
                        </span>
                      </div>
                      <div className="h-1.5 w-full overflow-hidden rounded-full bg-gray-800">
                        <div
                          className="h-full rounded-full bg-gradient-to-r from-fuchsia-500 to-emerald-400 transition-all"
                          style={{ width: `${progressPercent}%` }}
                        />
                      </div>
                    </div>
                  )}

                  <div className="mt-3 flex flex-wrap items-center justify-between gap-2">
                    {!isPending ? (
                      <p className="text-xs text-gray-400">
                        Placar final: {item.approveCount} a favor ·{" "}
                        {item.rejectCount} contra
                      </p>
                    ) : item.myVote ? (
                      <span
                        className={`inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-medium ${
                          item.myVote === "APPROVE"
                            ? "border-emerald-500/30 bg-emerald-500/10 text-emerald-200"
                            : "border-red-500/30 bg-red-500/10 text-red-200"
                        }`}
                      >
                        {item.myVote === "APPROVE" ? (
                          <>
                            <FiThumbsUp size={12} /> Você votou a favor
                          </>
                        ) : (
                          <>
                            <FiThumbsDown size={12} /> Você votou contra
                          </>
                        )}
                      </span>
                    ) : (
                      <div className="flex w-full gap-2">
                        <button
                          type="button"
                          disabled={!active || isVoting || queueFull}
                          onClick={() => void handleVote(item, "APPROVE")}
                          className="inline-flex flex-1 cursor-pointer items-center justify-center gap-1.5 rounded-lg border border-emerald-500/40 bg-emerald-500/15 px-3 py-2 text-xs font-semibold text-emerald-200 transition hover:bg-emerald-500/25 disabled:cursor-not-allowed disabled:opacity-40"
                        >
                          <FiThumbsUp size={13} />
                          {isVoting ? "Votando..." : "A favor"}
                        </button>
                        <button
                          type="button"
                          disabled={!active || isVoting}
                          onClick={() => void handleVote(item, "REJECT")}
                          className="inline-flex flex-1 cursor-pointer items-center justify-center gap-1.5 rounded-lg border border-red-500/40 bg-red-500/15 px-3 py-2 text-xs font-semibold text-red-200 transition hover:bg-red-500/25 disabled:cursor-not-allowed disabled:opacity-40"
                        >
                          <FiThumbsDown size={13} />
                          {isVoting ? "Votando..." : "Contra"}
                        </button>
                      </div>
                    )}
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </div>
    </section>
  );
}
