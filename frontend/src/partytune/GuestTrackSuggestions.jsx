import { useEffect, useRef, useState } from "react";
import { FiCheck, FiClock, FiMusic, FiSearch, FiSend, FiX } from "react-icons/fi";
import {
    listGuestTrackRequests,
    searchGuestTracks,
    submitGuestTrackRequest,
} from "./guestApi";

const STATUS_STYLES = {
    PENDING: {
        label: "Aguardando DJ",
        className: "border-amber-500/30 bg-amber-500/10 text-amber-200",
        icon: FiClock,
    },
    ACCEPTED: {
        label: "Aprovada",
        className: "border-emerald-500/30 bg-emerald-500/10 text-emerald-200",
        icon: FiCheck,
    },
    REJECTED: {
        label: "Recusada",
        className: "border-red-500/30 bg-red-500/10 text-red-200",
        icon: FiX,
    },
};

export default function GuestTrackSuggestions({ onSessionExpired }) {
    const [query, setQuery] = useState("");
    const [results, setResults] = useState([]);
    const [hasSearched, setHasSearched] = useState(false);
    const [searching, setSearching] = useState(false);
    const [submittingTrackId, setSubmittingTrackId] = useState(null);
    const [requests, setRequests] = useState([]);
    const [loadingRequests, setLoadingRequests] = useState(true);
    const [confirmation, setConfirmation] = useState("");
    const [error, setError] = useState("");
    const searchAbortRef = useRef(null);

    useEffect(() => {
        let active = true;
        let pending = false;

        async function loadRequests() {
            if (pending || document.visibilityState === "hidden") return;
            pending = true;
            try {
                const items = await listGuestTrackRequests();
                if (active) setRequests(items);
            } catch (err) {
                if (!active || err.name === "AbortError") return;
                if (err.status === 401) {
                    onSessionExpired?.(err.message);
                }
            } finally {
                pending = false;
                if (active) setLoadingRequests(false);
            }
        }

        void loadRequests();
        const timer = setInterval(loadRequests, 5000);
        document.addEventListener("visibilitychange", loadRequests);
        return () => {
            active = false;
            clearInterval(timer);
            document.removeEventListener("visibilitychange", loadRequests);
            searchAbortRef.current?.abort();
        };
    }, [onSessionExpired]);

    async function handleSearch(event) {
        event.preventDefault();
        const term = query.trim();
        if (!term || searching) return;

        const controller = new AbortController();
        searchAbortRef.current?.abort();
        searchAbortRef.current = controller;
        setSearching(true);
        setError("");
        setConfirmation("");
        try {
            const tracks = await searchGuestTracks(term, {
                signal: controller.signal,
            });
            if (!controller.signal.aborted) {
                setResults(tracks);
                setHasSearched(true);
            }
        } catch (err) {
            if (controller.signal.aborted) return;
            if (err.status === 401) {
                onSessionExpired?.(err.message);
                return;
            }
            setError(err.message);
        } finally {
            if (searchAbortRef.current === controller) {
                setSearching(false);
            }
        }
    }

    async function handleSuggest(track) {
        if (submittingTrackId) return;
        setSubmittingTrackId(track.id);
        setError("");
        setConfirmation("");
        try {
            const created = await submitGuestTrackRequest(track.id);
            setRequests((previous) => [
                created,
                ...previous.filter((item) => item.id !== created.id),
            ]);
            setConfirmation(
                `Pedido enviado! "${created.title}" aguarda aprovação do DJ.`,
            );
            setResults([]);
            setHasSearched(false);
            setQuery("");
        } catch (err) {
            if (err.status === 401) {
                onSessionExpired?.(err.message);
                return;
            }
            setError(err.message);
        } finally {
            setSubmittingTrackId(null);
        }
    }

    const pendingTrackIds = new Set(
        requests
            .filter((item) => item.status === "PENDING")
            .map((item) => item.trackId),
    );

    return (
        <div className="rounded-2xl border border-gray-800 bg-gray-950/80 p-5">
            <div className="mb-3 flex items-center gap-3">
                <div className="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
                    <FiMusic size={20} />
                </div>
                <div>
                    <h3 className="font-semibold text-white">Sugerir Música</h3>
                    <p className="text-xs leading-relaxed text-gray-400">
                        Pesquise uma faixa e envie como pedido para o DJ aprovar.
                    </p>
                </div>
            </div>

            <form onSubmit={handleSearch} className="mt-4 flex gap-2">
                <label htmlFor="guest-track-search" className="sr-only">
                    Buscar música ou artista
                </label>
                <div className="relative flex-1">
                    <FiSearch
                        size={15}
                        className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-gray-500"
                    />
                    <input
                        id="guest-track-search"
                        type="text"
                        value={query}
                        onChange={(event) => {
                            setQuery(event.target.value);
                            if (!event.target.value.trim()) {
                                setResults([]);
                                setHasSearched(false);
                            }
                        }}
                        placeholder="Buscar música ou artista..."
                        className="w-full rounded-xl border border-gray-800 bg-gray-900 py-2.5 pl-9 pr-3 text-sm text-white outline-none transition focus:border-fuchsia-500"
                    />
                </div>
                <button
                    type="submit"
                    disabled={searching || !query.trim()}
                    className="cursor-pointer rounded-xl bg-fuchsia-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-fuchsia-500 disabled:cursor-not-allowed disabled:opacity-50"
                >
                    {searching ? "Buscando..." : "Buscar"}
                </button>
            </form>

            {confirmation && (
                <p
                    role="status"
                    className="mt-3 rounded-xl border border-emerald-500/30 bg-emerald-500/10 px-3 py-2.5 text-xs text-emerald-200"
                >
                    {confirmation}
                </p>
            )}

            {error && (
                <p
                    role="alert"
                    className="mt-3 rounded-xl border border-red-500/40 bg-red-500/10 px-3 py-2.5 text-xs text-red-300"
                >
                    {error}
                </p>
            )}

            {results.length > 0 && (
                <ul className="mt-3 max-h-60 space-y-2 overflow-y-auto rounded-xl border border-gray-800 bg-gray-900/70 p-2">
                    {results.map((track) => {
                        const alreadyPending = pendingTrackIds.has(track.id);
                        const isSubmitting = submittingTrackId === track.id;
                        return (
                            <li
                                key={track.id}
                                className="flex items-center gap-3 rounded-lg p-2 transition hover:bg-gray-800/70"
                            >
                                {track.imageUrl ? (
                                    <img
                                        src={track.imageUrl}
                                        alt=""
                                        className="h-10 w-10 shrink-0 rounded-lg object-cover"
                                    />
                                ) : (
                                    <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-gray-800 text-gray-500">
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
                                <button
                                    type="button"
                                    disabled={alreadyPending || Boolean(submittingTrackId)}
                                    onClick={() => void handleSuggest(track)}
                                    className="inline-flex shrink-0 cursor-pointer items-center gap-1.5 rounded-lg bg-fuchsia-600/20 px-3 py-1.5 text-xs font-semibold text-fuchsia-200 transition hover:bg-fuchsia-600 hover:text-white disabled:cursor-not-allowed disabled:opacity-50"
                                >
                                    <FiSend size={12} />
                                    {alreadyPending
                                        ? "Já pedida"
                                        : isSubmitting
                                            ? "Enviando..."
                                            : "Sugerir"}
                                </button>
                            </li>
                        );
                    })}
                </ul>
            )}

            {hasSearched && !searching && results.length === 0 && !error && (
                <p className="mt-3 text-xs text-gray-400">
                    Nenhuma música encontrada para &ldquo;{query.trim()}&rdquo;.
                </p>
            )}

            <div className="mt-5 border-t border-gray-800 pt-4">
                <div className="mb-2.5 flex items-center justify-between">
                    <h4 className="text-xs font-semibold uppercase tracking-wider text-gray-400">
                        Seus pedidos
                    </h4>
                    <span className="text-xs text-gray-500">{requests.length}</span>
                </div>

                {loadingRequests ? (
                    <p className="text-xs text-gray-500">Carregando seus pedidos...</p>
                ) : requests.length === 0 ? (
                    <p className="text-xs text-gray-500">
                        Você ainda não enviou nenhum pedido nesta festa.
                    </p>
                ) : (
                    <ul className="max-h-52 space-y-2 overflow-y-auto">
                        {requests.map((item) => {
                            const badge =
                                STATUS_STYLES[item.status] || STATUS_STYLES.PENDING;
                            const BadgeIcon = badge.icon;
                            return (
                                <li
                                    key={item.id}
                                    className="flex items-center gap-3 rounded-xl border border-gray-800/80 bg-gray-900/50 p-2.5"
                                >
                                    {item.imageUrl ? (
                                        <img
                                            src={item.imageUrl}
                                            alt=""
                                            className="h-9 w-9 shrink-0 rounded-lg object-cover"
                                        />
                                    ) : (
                                        <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-gray-800 text-gray-500">
                                            <FiMusic size={14} />
                                        </div>
                                    )}
                                    <div className="min-w-0 flex-1">
                                        <p className="truncate text-xs font-medium text-white">
                                            {item.title}
                                        </p>
                                        <p className="truncate text-[11px] text-gray-400">
                                            {item.artist}
                                        </p>
                                    </div>
                                    <span
                                        className={`inline-flex shrink-0 items-center gap-1 rounded-full border px-2 py-0.5 text-[11px] font-medium ${badge.className}`}
                                    >
                    <BadgeIcon size={11} />
                                        {badge.label}
                  </span>
                                </li>
                            );
                        })}
                    </ul>
                )}
            </div>
        </div>
    );
}