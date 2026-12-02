import { useCallback, useEffect, useRef, useState } from "react";
import {
  FiCheck,
  FiInbox,
  FiMusic,
  FiRefreshCw,
  FiX,
} from "react-icons/fi";
import { roomApi } from "../room/api";
import { useRoom } from "../room/RoomContext";
import {
  acceptPartyTrackRequest,
  listPendingPartyTrackRequests,
  rejectPartyTrackRequest,
} from "./partyApi";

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

export default function DjModerationPanel({ activeParty }) {
  const { snapshot, updateSnapshot } = useRoom();
  const partyId = activeParty?.id ?? null;

  const [requests, setRequests] = useState([]);
  const [loading, setLoading] = useState(Boolean(partyId));
  const [refreshing, setRefreshing] = useState(false);
  const [moderatingIds, setModeratingIds] = useState(() => new Set());
  const [error, setError] = useState("");
  const [feedback, setFeedback] = useState(null);

  const pollAbortRef = useRef(null);
  const resolvedIdsRef = useRef(new Set());
  const feedbackTimerRef = useRef(null);

  const queueFull = (snapshot?.queue?.length || 0) >= MAX_QUEUE_SIZE;

  const showFeedback = useCallback((type, message) => {
    clearTimeout(feedbackTimerRef.current);
    setFeedback({ type, message });
    feedbackTimerRef.current = setTimeout(() => {
      setFeedback(null);
    }, 4000);
  }, []);

  const loadPendingRequests = useCallback(
    async ({ force = false } = {}) => {
      if (!partyId) return;
      if (!force && document.visibilityState === "hidden") return;

      const controller = new AbortController();
      pollAbortRef.current?.abort();
      pollAbortRef.current = controller;

      try {
        const items = await listPendingPartyTrackRequests(controller.signal);
        if (controller.signal.aborted) return;
        const filtered = items.filter(
          (item) => !resolvedIdsRef.current.has(item.id),
        );
        setRequests(filtered);
        setError("");
      } catch (err) {
        if (controller.signal.aborted || err.name === "AbortError") return;
        setError(err.message || "Não foi possível carregar os pedidos.");
      } finally {
        if (pollAbortRef.current === controller) {
          pollAbortRef.current = null;
          setLoading(false);
        }
      }
    },
    [partyId],
  );

  async function handleManualRefresh() {
    if (!partyId || refreshing) return;
    setRefreshing(true);
    try {
      await loadPendingRequests({ force: true });
    } finally {
      setRefreshing(false);
    }
  }

  useEffect(() => {
    if (!partyId) return undefined;

    void loadPendingRequests();
    const timer = setInterval(() => {
      void loadPendingRequests();
    }, 4000);
    const onVisibility = () => {
      if (document.visibilityState === "visible") {
        void loadPendingRequests();
      }
    };
    document.addEventListener("visibilitychange", onVisibility);

    return () => {
      clearInterval(timer);
      clearTimeout(feedbackTimerRef.current);
      document.removeEventListener("visibilitychange", onVisibility);
      pollAbortRef.current?.abort();
    };
  }, [partyId, loadPendingRequests]);

  async function handleModerate(item, action) {
    if (moderatingIds.has(item.id)) return;

    // Cancela qualquer polling em voo para evitar sobrescrever com estado antigo.
    pollAbortRef.current?.abort();
    setError("");
    setModeratingIds((previous) => {
      const next = new Set(previous);
      next.add(item.id);
      return next;
    });

    try {
      if (action === "accept") {
        await acceptPartyTrackRequest(item.id);
        resolvedIdsRef.current.add(item.id);
        setRequests((previous) =>
          previous.filter((entry) => entry.id !== item.id),
        );
        showFeedback(
          "accepted",
          `"${item.title}" foi adicionada à fila da festa.`,
        );
        // Garante atualização imediata da fila mesmo se o WebSocket estiver reconectando.
        void roomApi("")
          .then((roomInfo) => {
            if (roomInfo?.state) updateSnapshot(roomInfo.state);
          })
          .catch(() => {});
      } else {
        await rejectPartyTrackRequest(item.id);
        resolvedIdsRef.current.add(item.id);
        setRequests((previous) =>
          previous.filter((entry) => entry.id !== item.id),
        );
        showFeedback("rejected", `Pedido de ${item.guestName} recusado.`);
      }
    } catch (err) {
      if (err.code === "TRACK_REQUEST_ALREADY_MODERATED") {
        resolvedIdsRef.current.add(item.id);
        setRequests((previous) =>
          previous.filter((entry) => entry.id !== item.id),
        );
      } else {
        setError(err.message || "Não foi possível moderar o pedido.");
      }
    } finally {
      setModeratingIds((previous) => {
        const next = new Set(previous);
        next.delete(item.id);
        return next;
      });
    }
  }

  return (
    <section
      aria-label="Pedidos dos Convidados"
      className="flex h-[34rem] min-w-0 flex-col overflow-hidden rounded-2xl border border-gray-800 bg-gray-950 xl:sticky xl:top-0 xl:h-[clamp(32rem,100cqh,42rem)]"
    >
      <header className="flex items-center justify-between gap-3 shrink-0 border-b border-gray-800 px-4 py-3">
        <div className="flex min-w-0 items-center gap-3">
          <span className="rounded-xl bg-fuchsia-500/10 p-2.5 text-fuchsia-400 shrink-0">
            <FiInbox size={20} />
          </span>
          <div className="min-w-0">
            <div className="flex items-center gap-2">
              <h2 className="truncate font-semibold">Moderação da Festa</h2>
              {partyId && requests.length > 0 && (
                <span className="inline-flex items-center justify-center rounded-full bg-fuchsia-500/20 px-2 py-0.5 text-xs font-semibold text-fuchsia-300">
                  {requests.length}
                </span>
              )}
            </div>
            <p className="mt-0.5 truncate text-xs text-gray-500">
              Pedidos de músicas enviados pelos convidados
            </p>
          </div>
        </div>
        {partyId && (
          <button
            type="button"
            onClick={() => void handleManualRefresh()}
            disabled={refreshing}
            aria-label="Atualizar pedidos pendentes"
            title="Atualizar pedidos"
            className="shrink-0 cursor-pointer rounded-lg p-2 text-gray-400 transition hover:bg-gray-900 hover:text-white disabled:cursor-not-allowed disabled:opacity-50"
          >
            <FiRefreshCw
              size={15}
              className={refreshing ? "animate-spin" : ""}
            />
          </button>
        )}
      </header>

      <div className="flex min-h-0 flex-1 flex-col overflow-hidden p-4">
        {feedback && (
          <p
            role="status"
            className={`mb-3 shrink-0 rounded-xl border px-3 py-2 text-xs ${
              feedback.type === "accepted"
                ? "border-emerald-500/30 bg-emerald-500/10 text-emerald-200"
                : "border-gray-700 bg-gray-900 text-gray-300"
            }`}
          >
            {feedback.message}
          </p>
        )}

        {error && (
          <p
            role="alert"
            className="mb-3 shrink-0 rounded-xl border border-red-500/40 bg-red-500/10 px-3 py-2 text-xs text-red-300"
          >
            {error}
          </p>
        )}

        {partyId && queueFull && requests.length > 0 && (
          <p
            role="status"
            className="mb-3 shrink-0 rounded-xl border border-amber-500/30 bg-amber-500/10 px-3 py-2 text-xs text-amber-200"
          >
            A fila atingiu o limite de {MAX_QUEUE_SIZE} músicas. Remova uma
            faixa da fila para aceitar novos pedidos.
          </p>
        )}

        {!partyId ? (
          <div className="flex flex-1 flex-col items-center justify-center px-4 text-center">
            <div className="mb-4 flex h-16 w-16 items-center justify-center rounded-2xl border border-gray-800 bg-gray-900 text-fuchsia-400">
              <FiInbox size={28} />
            </div>
            <h3 className="text-sm font-semibold text-gray-200">
              Nenhuma festa ativa
            </h3>
            <p className="mt-2 max-w-xs text-xs leading-relaxed text-gray-400">
              Inicie uma festa para receber e moderar os pedidos musicais
              enviados pelos convidados.
            </p>
          </div>
        ) : loading ? (
          <div className="flex flex-1 items-center justify-center">
            <p role="status" className="text-xs text-gray-400">
              Carregando pedidos pendentes...
            </p>
          </div>
        ) : requests.length === 0 ? (
          <div className="flex flex-1 flex-col items-center justify-center px-4 text-center">
            <div className="mb-4 flex h-16 w-16 items-center justify-center rounded-2xl border border-gray-800 bg-gray-900 text-fuchsia-400">
              <FiInbox size={28} />
            </div>
            <h3 className="text-sm font-semibold text-gray-200">
              Nenhum pedido pendente no momento
            </h3>
            <p className="mt-2 max-w-xs text-xs leading-relaxed text-gray-400">
              Quando os convidados sugerirem faixas pelo código da festa, elas
              aparecerão aqui em ordem de chegada para você aprovar ou recusar.
            </p>
          </div>
        ) : (
          <ul className="min-h-0 flex-1 space-y-3 overflow-y-auto pr-1">
            {requests.map((item) => {
              const busy = moderatingIds.has(item.id);
              const duration = formatDuration(item.durationMs);
              const requestedTime = formatTime(item.requestedAt);
              return (
                <li
                  key={item.id}
                  className="rounded-xl border border-gray-800 bg-gray-900/70 p-3 transition hover:border-gray-700"
                >
                  <div className="flex items-start gap-3">
                    {item.imageUrl ? (
                      <img
                        src={item.imageUrl}
                        alt=""
                        className="h-11 w-11 shrink-0 rounded-lg object-cover"
                      />
                    ) : (
                      <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-lg bg-gray-800 text-gray-500">
                        <FiMusic size={18} />
                      </div>
                    )}
                    <div className="min-w-0 flex-1">
                      <p className="truncate text-sm font-semibold text-white">
                        {item.title}
                      </p>
                      <p className="truncate text-xs text-gray-400">
                        {item.artist}
                        {duration ? ` · ${duration}` : ""}
                      </p>
                      <p className="mt-1 truncate text-[11px] text-fuchsia-300/90">
                        Pedido por {item.guestName}
                        {requestedTime ? ` · ${requestedTime}` : ""}
                      </p>
                    </div>
                  </div>

                  <div className="mt-3 flex items-center gap-2">
                    <button
                      type="button"
                      disabled={busy || queueFull}
                      onClick={() => void handleModerate(item, "accept")}
                      className="inline-flex flex-1 cursor-pointer items-center justify-center gap-1.5 rounded-lg bg-emerald-600/20 px-3 py-2 text-xs font-semibold text-emerald-200 transition hover:bg-emerald-600 hover:text-white disabled:cursor-not-allowed disabled:opacity-40"
                    >
                      <FiCheck size={14} />
                      {busy ? "Processando..." : "Aceitar"}
                    </button>
                    <button
                      type="button"
                      disabled={busy}
                      onClick={() => void handleModerate(item, "reject")}
                      className="inline-flex flex-1 cursor-pointer items-center justify-center gap-1.5 rounded-lg border border-red-500/30 bg-red-500/10 px-3 py-2 text-xs font-semibold text-red-200 transition hover:bg-red-600 hover:text-white disabled:cursor-not-allowed disabled:opacity-40"
                    >
                      <FiX size={14} />
                      Recusar
                    </button>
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
