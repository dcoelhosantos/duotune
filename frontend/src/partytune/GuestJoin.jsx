import { useCallback, useEffect, useState } from "react";
import {
    FiArrowLeft,
    FiCamera,
    FiHeadphones,
    FiList,
    FiLogOut,
    FiMusic,
} from "react-icons/fi";
import { Link } from "react-router-dom";
import GuestTrackSuggestions from "./GuestTrackSuggestions";
import {
    getCurrentGuestSession,
    getGuestRoom,
    joinParty,
    leaveParty,
    saveGuestSession,
} from "./guestApi";

export default function GuestJoin() {
    const [partyCode, setPartyCode] = useState("");
    const [displayName, setDisplayName] = useState("");
    const [guest, setGuest] = useState(null);
    const [roomView, setRoomView] = useState(null);
    const [error, setError] = useState("");
    const [isLoading, setIsLoading] = useState(false);
    const [isCheckingSession, setIsCheckingSession] = useState(true);
    const [isLeaving, setIsLeaving] = useState(false);

    const handleSessionExpired = useCallback((message) => {
        setGuest(null);
        setRoomView(null);
        setError(
            message || "O DJ encerrou a festa e sua sessão foi finalizada.",
        );
    }, []);

    useEffect(() => {
        let active = true;
        getCurrentGuestSession()
            .then((current) => {
                if (active && current) setGuest(current);
            })
            .catch((sessionError) => {
                if (
                    active &&
                    (sessionError.status !== 401 ||
                        sessionError.code === "GUEST_SESSION_EXPIRED")
                ) {
                    setError(sessionError.message);
                }
            })
            .finally(() => {
                if (active) setIsCheckingSession(false);
            });
        return () => {
            active = false;
        };
    }, []);

    useEffect(() => {
        if (!guest) return;
        let active = true;
        let pending = false;

        async function loadRoom() {
            if (pending || document.visibilityState === "hidden") return;
            pending = true;
            try {
                const view = await getGuestRoom();
                if (active) setRoomView(view);
            } catch (roomError) {
                if (!active || roomError.name === "AbortError") return;
                if (roomError.status === 401) {
                    handleSessionExpired(roomError.message);
                }
            } finally {
                pending = false;
            }
        }

        void loadRoom();
        const timer = setInterval(loadRoom, 5000);
        document.addEventListener("visibilitychange", loadRoom);
        return () => {
            active = false;
            clearInterval(timer);
            document.removeEventListener("visibilitychange", loadRoom);
        };
    }, [guest, handleSessionExpired]);

    async function handleSubmit(event) {
        event.preventDefault();
        setError("");
        setIsLoading(true);
        try {
            const session = await joinParty(partyCode.trim(), displayName.trim());
            saveGuestSession(session);
            setRoomView(null);
            setGuest({
                guestId: session.guestId,
                displayName: session.displayName,
                partyId: session.partyId,
                partyCode: session.partyCode,
                joinedAt: session.joinedAt,
            });
        } catch (joinError) {
            setError(joinError.message);
        } finally {
            setIsLoading(false);
        }
    }

    async function handleLeave() {
        setError("");
        setIsLeaving(true);
        try {
            await leaveParty();
            setGuest(null);
            setRoomView(null);
            setPartyCode("");
            setDisplayName("");
        } catch (leaveError) {
            setError(leaveError.message);
        } finally {
            setIsLeaving(false);
        }
    }

    const isDjLoggedIn = Boolean(localStorage.getItem("accessToken"));
    const currentTrack = roomView?.currentTrack || null;
    const queue = roomView?.queue || [];

    return (
        <main className="flex min-h-screen items-center justify-center bg-gray-950 px-5 py-10 text-white">
            <section
                className={`w-full ${guest ? "max-w-5xl" : "max-w-md"} rounded-2xl border border-gray-800 bg-gray-900 p-7 shadow-xl transition-all`}
            >
                <div className="mb-4 flex items-center justify-between gap-3">
                    <Link
                        to={isDjLoggedIn ? "/" : "/entrar"}
                        className="inline-flex items-center gap-1.5 text-xs font-medium text-gray-400 transition hover:text-fuchsia-300"
                    >
                        <FiArrowLeft size={14} />{" "}
                        {isDjLoggedIn ? "Voltar para área do DJ" : "Voltar para login de DJ"}
                    </Link>
                    <p className="text-sm font-semibold uppercase tracking-widest text-fuchsia-400">
                        PartyTune
                    </p>
                </div>

                {isCheckingSession ? (
                    <p role="status" className="text-sm text-gray-300">
                        Verificando sua sessão...
                    </p>
                ) : guest ? (
                    <div className="space-y-6">
                        <div
                            role="status"
                            className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-emerald-500/30 bg-emerald-500/10 p-4 text-emerald-200"
                        >
                            <div>
                                <p className="font-semibold">Você entrou na festa.</p>
                                <p className="mt-1 text-sm">
                                    Seu nome na sala: {guest.displayName}
                                </p>
                                <p className="text-sm">Código: {guest.partyCode}</p>
                                <p className="mt-2 text-xs text-emerald-300/80">
                                    Sua sessão termina quando o DJ encerrar a festa.
                                </p>
                            </div>
                            <button
                                type="button"
                                onClick={handleLeave}
                                disabled={isLeaving}
                                className="inline-flex cursor-pointer items-center gap-2 rounded-lg border border-gray-600 bg-gray-950/60 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-gray-800 disabled:cursor-not-allowed disabled:opacity-50"
                            >
                                <FiLogOut size={16} />
                                {isLeaving ? "Saindo..." : "Sair da festa"}
                            </button>
                        </div>

                        {error && (
                            <p
                                role="alert"
                                className="rounded-lg border border-red-500/40 bg-red-500/10 p-3 text-sm text-red-300"
                            >
                                {error}
                            </p>
                        )}

                        <div className="rounded-2xl border border-fuchsia-500/20 bg-gradient-to-br from-purple-950/70 via-gray-950 to-gray-950 p-5 space-y-5">
                            <div className="flex items-center gap-4">
                                {currentTrack?.imageUrl ? (
                                    <img
                                        src={currentTrack.imageUrl}
                                        alt=""
                                        className="h-14 w-14 shrink-0 rounded-xl object-cover shadow-md"
                                    />
                                ) : (
                                    <div className="flex h-14 w-14 shrink-0 items-center justify-center rounded-xl bg-fuchsia-500/20 text-fuchsia-300">
                                        <FiHeadphones size={24} />
                                    </div>
                                )}
                                <div className="min-w-0 flex-1">
                                    <div className="flex flex-wrap items-center gap-2">
                                        <p className="text-xs font-semibold uppercase tracking-wider text-fuchsia-300">
                                            Tocando agora na festa
                                        </p>
                                        {currentTrack && (
                                            <span
                                                className={`rounded-full border px-2 py-0.5 text-[11px] font-medium ${
                                                    roomView?.playing
                                                        ? "border-emerald-500/30 bg-emerald-500/10 text-emerald-300"
                                                        : "border-gray-700 bg-gray-900 text-gray-300"
                                                }`}
                                            >
                        {roomView?.playing ? "Tocando" : "Pausada"}
                      </span>
                                        )}
                                    </div>
                                    <h2 className="truncate text-lg font-bold text-white">
                                        {currentTrack
                                            ? currentTrack.title
                                            : "Aguardando o DJ iniciar a reprodução"}
                                    </h2>
                                    <p className="truncate text-xs text-gray-400">
                                        {currentTrack
                                            ? currentTrack.artist
                                            : "Acompanhe por aqui a faixa atual e a fila aprovada pelo DJ."}
                                    </p>
                                </div>
                            </div>

                            <div className="border-t border-white/10 pt-4">
                                <h3 className="mb-3 flex items-center gap-2 text-xs font-semibold uppercase tracking-wider text-gray-300">
                                    <FiList className="text-fuchsia-400" /> Fila da festa ·{" "}
                                    {queue.length}
                                </h3>
                                {queue.length === 0 ? (
                                    <p className="text-xs text-gray-400">
                                        A fila está vazia no momento. Sugira uma música para o DJ!
                                    </p>
                                ) : (
                                    <ol className="max-h-48 space-y-2 overflow-y-auto">
                                        {queue.map((entry, index) => (
                                            <li
                                                key={entry.id}
                                                className="flex items-center gap-3 rounded-xl border border-gray-800/80 bg-gray-900/60 p-2.5"
                                            >
                                                {entry.track.imageUrl ? (
                                                    <img
                                                        src={entry.track.imageUrl}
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
                                                        {entry.track.title}
                                                    </p>
                                                    <p className="truncate text-[11px] text-gray-400">
                                                        {index === 0 ? "No player" : `${index + 1}ª na fila`}{" "}
                                                        · {entry.track.artist}
                                                    </p>
                                                </div>
                                            </li>
                                        ))}
                                    </ol>
                                )}
                            </div>
                        </div>

                        <div className="grid gap-4 md:grid-cols-2 items-start">
                            <GuestTrackSuggestions onSessionExpired={handleSessionExpired} />

                            <div className="rounded-2xl border border-gray-800 bg-gray-950/80 p-5">
                                <div className="mb-3 inline-flex h-10 w-10 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
                                    <FiCamera size={20} />
                                </div>
                                <h3 className="font-semibold text-white">
                                    Enviar Foto para o Álbum
                                </h3>
                                <p className="mt-1 text-xs leading-relaxed text-gray-400">
                                    Compartilhe registros da festa para o DJ aprovar no álbum
                                    oficial do evento.
                                </p>
                                <div className="mt-4 flex items-center gap-2 rounded-xl border border-dashed border-gray-800 bg-gray-900/60 px-3 py-2.5 text-xs text-gray-400">
                                    <FiCamera size={14} className="text-fuchsia-400 shrink-0" />
                                    <span>
                    Espaço reservado para envio de fotos da festa ao DJ.
                  </span>
                                </div>
                            </div>
                        </div>
                    </div>
                ) : (
                    <>
                        <h1 className="mb-2 text-3xl font-bold">Entrar na festa</h1>
                        <p className="mb-7 text-sm text-gray-400">
                            Entre como convidado, sem criar uma conta.
                        </p>
                        <form className="space-y-5" onSubmit={handleSubmit}>
                            {error && (
                                <p
                                    role="alert"
                                    className="rounded-lg border border-red-500/40 bg-red-500/10 p-3 text-sm text-red-300"
                                >
                                    {error}
                                </p>
                            )}
                            <div>
                                <label
                                    htmlFor="party-code"
                                    className="mb-1 block text-sm text-gray-300"
                                >
                                    Código da festa
                                </label>
                                <input
                                    id="party-code"
                                    autoComplete="off"
                                    required
                                    maxLength={64}
                                    value={partyCode}
                                    onChange={(event) =>
                                        setPartyCode(event.target.value.toUpperCase())
                                    }
                                    className="w-full rounded-lg border border-gray-700 bg-gray-950 p-3 text-white outline-none transition focus:border-fuchsia-500 focus:ring-1 focus:ring-fuchsia-500"
                                />
                            </div>
                            <div>
                                <label
                                    htmlFor="guest-name"
                                    className="mb-1 block text-sm text-gray-300"
                                >
                                    Nome para aparecer na festa
                                </label>
                                <input
                                    id="guest-name"
                                    autoComplete="nickname"
                                    required
                                    minLength={2}
                                    maxLength={100}
                                    value={displayName}
                                    onChange={(event) => setDisplayName(event.target.value)}
                                    className="w-full rounded-lg border border-gray-700 bg-gray-950 p-3 text-white outline-none transition focus:border-fuchsia-500 focus:ring-1 focus:ring-fuchsia-500"
                                />
                            </div>
                            <button
                                type="submit"
                                disabled={isLoading}
                                className="w-full cursor-pointer rounded-lg bg-fuchsia-600 p-3 font-semibold transition hover:bg-fuchsia-500 disabled:cursor-not-allowed disabled:opacity-50"
                            >
                                {isLoading ? "Entrando..." : "Entrar na festa"}
                            </button>
                        </form>
                    </>
                )}
            </section>
        </main>
    );
}