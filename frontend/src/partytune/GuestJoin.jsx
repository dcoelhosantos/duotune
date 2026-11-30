import { useEffect, useState } from "react";
import { getCurrentGuestSession, joinParty, leaveParty, saveGuestSession } from "./guestApi";

export default function GuestJoin() {
  const [partyCode, setPartyCode] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [guest, setGuest] = useState(null);
  const [error, setError] = useState("");
  const [isLoading, setIsLoading] = useState(false);
  const [isCheckingSession, setIsCheckingSession] = useState(true);
  const [isLeaving, setIsLeaving] = useState(false);

  useEffect(() => {
    let active = true;
    getCurrentGuestSession()
      .then((current) => {
        if (active && current) setGuest(current);
      })
      .catch((sessionError) => {
        if (active && (sessionError.status !== 401 || sessionError.code === "GUEST_SESSION_EXPIRED")) {
          setError(sessionError.message);
        }
      })
      .finally(() => {
        if (active) setIsCheckingSession(false);
      });
    return () => { active = false; };
  }, []);

  async function handleSubmit(event) {
    event.preventDefault();
    setError("");
    setIsLoading(true);
    try {
      const session = await joinParty(partyCode.trim(), displayName.trim());
      saveGuestSession(session);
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
      setPartyCode("");
      setDisplayName("");
    } catch (leaveError) {
      setError(leaveError.message);
    } finally {
      setIsLeaving(false);
    }
  }

  return (
    <main className="flex min-h-screen items-center justify-center bg-gray-950 px-5 py-10 text-white">
      <section className="w-full max-w-md rounded-2xl border border-gray-800 bg-gray-900 p-7 shadow-xl">
        <p className="mb-2 text-sm font-semibold uppercase tracking-widest text-fuchsia-400">PartyTune</p>
        <h1 className="mb-2 text-3xl font-bold">Entrar na festa</h1>
        <p className="mb-7 text-sm text-gray-400">Entre como convidado, sem criar uma conta.</p>

        {isCheckingSession ? (
          <p role="status" className="text-sm text-gray-300">Verificando sua sessão...</p>
        ) : guest ? (
          <div role="status" className="rounded-xl border border-emerald-500/30 bg-emerald-500/10 p-4 text-emerald-200">
            <p className="font-semibold">Você entrou na festa.</p>
            <p className="mt-2 text-sm">Seu nome na sala: {guest.displayName}</p>
            <p className="text-sm">Código: {guest.partyCode}</p>
            <p className="mt-3 text-xs text-emerald-300/80">Sua sessão termina quando o DJ encerrar a festa.</p>
            {error && <p role="alert" className="mt-3 text-sm text-red-300">{error}</p>}
            <button
              type="button"
              onClick={handleLeave}
              disabled={isLeaving}
              className="mt-4 w-full rounded-lg border border-gray-600 p-3 font-semibold transition hover:bg-gray-800 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {isLeaving ? "Saindo..." : "Sair da festa"}
            </button>
          </div>
        ) : (
          <form className="space-y-5" onSubmit={handleSubmit}>
            {error && (
              <p role="alert" className="rounded-lg border border-red-500/40 bg-red-500/10 p-3 text-sm text-red-300">
                {error}
              </p>
            )}
            <div>
              <label htmlFor="party-code" className="mb-1 block text-sm text-gray-300">Código da festa</label>
              <input
                id="party-code"
                autoComplete="off"
                required
                maxLength={64}
                value={partyCode}
                onChange={(event) => setPartyCode(event.target.value.toUpperCase())}
                className="w-full rounded-lg border border-gray-700 bg-gray-950 p-3 text-white outline-none transition focus:border-fuchsia-500 focus:ring-1 focus:ring-fuchsia-500"
              />
            </div>
            <div>
              <label htmlFor="guest-name" className="mb-1 block text-sm text-gray-300">Nome para aparecer na festa</label>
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
              className="w-full rounded-lg bg-fuchsia-600 p-3 font-semibold transition hover:bg-fuchsia-500 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {isLoading ? "Entrando..." : "Entrar na festa"}
            </button>
          </form>
        )}
      </section>
    </main>
  );
}
