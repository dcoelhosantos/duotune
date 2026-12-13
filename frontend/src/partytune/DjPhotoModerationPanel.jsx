import { useCallback, useEffect, useRef, useState } from "react";
import { FiCamera, FiCheck, FiRefreshCw, FiX } from "react-icons/fi";
import { listPendingPartyPhotos, moderatePartyPhoto } from "./partyApi";

function formatTime(value) {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "";
  return date.toLocaleTimeString("pt-BR", {
    hour: "2-digit",
    minute: "2-digit",
  });
}

function PendingPhotoCard({ photo, busy, disabled, onModerate }) {
  return (
    <article className="overflow-hidden rounded-xl border border-gray-800 bg-gray-900/70">
      <img
        src={photo.imageData}
        alt={`Foto enviada por ${photo.guestName}`}
        className="max-h-56 w-full bg-gray-950 object-contain"
      />
      <div className="flex items-center justify-between gap-3 px-3 py-2.5">
        <div className="min-w-0">
          <p className="truncate text-sm font-medium text-white">
            {photo.guestName}
          </p>
          <p className="text-xs text-gray-500">
            Enviada às {formatTime(photo.submittedAt)}
          </p>
        </div>
        <div className="flex shrink-0 gap-2">
          <button
            type="button"
            onClick={() => onModerate(photo, "reject")}
            disabled={disabled}
            aria-label={`Recusar foto de ${photo.guestName}`}
            className="cursor-pointer rounded-lg border border-gray-700 p-2 text-gray-300 hover:bg-gray-800 disabled:opacity-50"
          >
            <FiX size={16} />
          </button>
          <button
            type="button"
            onClick={() => onModerate(photo, "accept")}
            disabled={disabled}
            aria-label={`Aprovar foto de ${photo.guestName}`}
            className="cursor-pointer rounded-lg bg-emerald-600 p-2 text-white hover:bg-emerald-500 disabled:opacity-50"
          >
            {busy ? (
              <span className="block h-4 w-4 animate-spin rounded-full border-2 border-white/40 border-t-white" />
            ) : (
              <FiCheck size={16} />
            )}
          </button>
        </div>
      </div>
    </article>
  );
}

export default function DjPhotoModerationPanel({ activeParty }) {
  const partyId = activeParty?.id ?? null;
  const [photos, setPhotos] = useState([]);
  const [loading, setLoading] = useState(Boolean(partyId));
  const [refreshing, setRefreshing] = useState(false);
  const [busyId, setBusyId] = useState(null);
  const [error, setError] = useState("");
  const [feedback, setFeedback] = useState("");
  const pollAbortRef = useRef(null);

  const loadPhotos = useCallback(
    async ({ force = false } = {}) => {
      if (!partyId || (!force && document.visibilityState === "hidden")) return;
      const controller = new AbortController();
      pollAbortRef.current?.abort();
      pollAbortRef.current = controller;

      try {
        const items = await listPendingPartyPhotos(controller.signal);
        if (!controller.signal.aborted) {
          setPhotos(items);
          setError("");
        }
      } catch (err) {
        if (!controller.signal.aborted && err.name !== "AbortError") {
          setError(err.message || "Não foi possível carregar as fotos.");
        }
      } finally {
        if (pollAbortRef.current === controller) {
          pollAbortRef.current = null;
          setLoading(false);
        }
      }
    },
    [partyId],
  );

  useEffect(() => {
    if (!partyId) {
      return undefined;
    }

    const initialTimer = setTimeout(() => {
      void loadPhotos();
    }, 0);
    const timer = setInterval(() => void loadPhotos(), 4000);
    const onVisibility = () => {
      if (document.visibilityState === "visible") void loadPhotos();
    };
    document.addEventListener("visibilitychange", onVisibility);

    return () => {
      clearTimeout(initialTimer);
      clearInterval(timer);
      document.removeEventListener("visibilitychange", onVisibility);
      pollAbortRef.current?.abort();
    };
  }, [partyId, loadPhotos]);

  async function refresh() {
    setRefreshing(true);
    try {
      await loadPhotos({ force: true });
    } finally {
      setRefreshing(false);
    }
  }

  async function moderate(photo, action) {
    if (busyId !== null) return;
    pollAbortRef.current?.abort();
    setBusyId(photo.id);
    setError("");
    setFeedback("");

    try {
      await moderatePartyPhoto(photo.id, action);
      setPhotos((items) => items.filter((item) => item.id !== photo.id));
      setFeedback(
        action === "accept" ? "Foto adicionada ao álbum." : "Foto recusada.",
      );
    } catch (err) {
      setError(err.message || "Não foi possível moderar a foto.");
    } finally {
      setBusyId(null);
    }
  }

  return (
    <section
      aria-label="Moderação das fotos da festa"
      className="flex h-[27rem] min-w-0 flex-col overflow-hidden rounded-2xl border border-gray-800 bg-gray-950"
    >
      <header className="flex shrink-0 items-center justify-between gap-3 border-b border-gray-800 px-4 py-3">
        <div className="flex min-w-0 items-center gap-3">
          <span className="shrink-0 rounded-xl bg-fuchsia-500/10 p-2.5 text-fuchsia-400">
            <FiCamera size={20} />
          </span>
          <div className="min-w-0">
            <h2 className="truncate font-semibold">Fotos para aprovação</h2>
            <p className="mt-0.5 truncate text-xs text-gray-500">
              O DJ escolhe o que entra no álbum
            </p>
          </div>
          {partyId && photos.length > 0 && (
            <span className="rounded-full bg-fuchsia-500/20 px-2 py-0.5 text-xs font-semibold text-fuchsia-300">
              {photos.length}
            </span>
          )}
        </div>
        {partyId && (
          <button
            type="button"
            onClick={() => void refresh()}
            disabled={refreshing}
            aria-label="Atualizar fotos pendentes"
            className="shrink-0 cursor-pointer rounded-lg p-2 text-gray-400 hover:bg-gray-900 hover:text-white disabled:opacity-50"
          >
            <FiRefreshCw
              size={15}
              className={refreshing ? "animate-spin" : ""}
            />
          </button>
        )}
      </header>

      <div className="min-h-0 flex-1 overflow-y-auto p-4">
        {feedback && (
          <p
            role="status"
            className="mb-3 rounded-xl border border-emerald-500/30 bg-emerald-500/10 px-3 py-2 text-xs text-emerald-200"
          >
            {feedback}
          </p>
        )}
        {error && (
          <p
            role="alert"
            className="mb-3 rounded-xl border border-red-500/40 bg-red-500/10 px-3 py-2 text-xs text-red-300"
          >
            {error}
          </p>
        )}

        {!partyId ? (
          <p className="flex h-full items-center justify-center px-4 text-center text-sm text-gray-500">
            Inicie uma festa para receber fotos dos convidados.
          </p>
        ) : loading ? (
          <p role="status" className="py-8 text-center text-sm text-gray-400">
            Carregando fotos...
          </p>
        ) : photos.length === 0 ? (
          <p className="flex h-full items-center justify-center px-4 text-center text-sm text-gray-500">
            Nenhuma foto aguardando aprovação.
          </p>
        ) : (
          <div className="space-y-4">
            {photos.map((photo) => (
              <PendingPhotoCard
                key={photo.id}
                photo={photo}
                busy={busyId === photo.id}
                disabled={busyId !== null}
                onModerate={(item, action) => void moderate(item, action)}
              />
            ))}
          </div>
        )}
      </div>
    </section>
  );
}
