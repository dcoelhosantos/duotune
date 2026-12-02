import { useEffect, useState } from "react";
import { FiDisc, FiPower, FiX } from "react-icons/fi";

function defaultPlaylistName(joinCode) {
  const today = new Date().toLocaleDateString("pt-BR");
  return `Festa ${joinCode} · ${today}`;
}

export default function ClosePartyModal({
  party,
  closing,
  error,
  onClose,
  onConfirm,
}) {
  const playedCount = party?.playedTracksCount ?? 0;
  const [playlistName, setPlaylistName] = useState(() =>
    party ? defaultPlaylistName(party.joinCode) : "",
  );

  useEffect(() => {
    function handleKeyDown(event) {
      if (event.key === "Escape" && !closing) {
        onClose();
      }
    }
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [closing, onClose]);

  if (!party) return null;

  function handleSubmit(event) {
    event.preventDefault();
    if (closing) return;
    onConfirm(playedCount > 0 ? playlistName.trim() : "");
  }

  return (
    <div
      className="fixed inset-0 z-50 grid place-items-center bg-black/75 p-4 backdrop-blur-sm"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !closing) {
          onClose();
        }
      }}
    >
      <section
        role="dialog"
        aria-modal="true"
        aria-labelledby="close-party-title"
        className="w-full max-w-md rounded-2xl border border-gray-700 bg-gray-950 p-6 text-white shadow-2xl shadow-black/60"
      >
        <div className="flex items-start justify-between gap-4">
          <div className="flex items-center gap-3">
            <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
              <FiPower size={20} />
            </span>
            <div>
              <h2 id="close-party-title" className="text-lg font-bold">
                Encerrar festa {party.joinCode}?
              </h2>
              <p className="mt-0.5 text-xs text-gray-400">
                Os convidados serão desconectados da sala.
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={closing}
            aria-label="Fechar modal"
            className="cursor-pointer rounded-lg p-1.5 text-gray-400 transition hover:bg-gray-800 hover:text-white disabled:opacity-40"
          >
            <FiX size={18} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="mt-5 space-y-4">
          {playedCount > 0 ? (
            <div className="space-y-3 rounded-xl border border-fuchsia-500/25 bg-fuchsia-500/10 p-4">
              <div className="flex items-center gap-2 text-sm font-semibold text-fuchsia-200">
                <FiDisc className="shrink-0" />
                <span>
                  {playedCount === 1
                    ? "1 música tocada será salva como playlist"
                    : `${playedCount} músicas tocadas serão salvas como playlist`}
                </span>
              </div>
              <p className="text-xs leading-relaxed text-gray-300">
                A playlist será salva automaticamente na sua Biblioteca apenas
                com as faixas que efetivamente tocaram durante a festa. Você
                também pode renomeá-la agora ou depois.
              </p>
              <div>
                <label
                  htmlFor="final-playlist-name"
                  className="mb-1.5 block text-xs font-medium text-gray-200"
                >
                  Nome da playlist final
                </label>
                <input
                  id="final-playlist-name"
                  type="text"
                  maxLength={100}
                  disabled={closing}
                  value={playlistName}
                  onChange={(event) => setPlaylistName(event.target.value)}
                  placeholder={defaultPlaylistName(party.joinCode)}
                  className="w-full rounded-xl border border-gray-700 bg-gray-900 px-3.5 py-2.5 text-sm text-white outline-none transition focus:border-fuchsia-500 disabled:opacity-50"
                />
              </div>
            </div>
          ) : (
            <div className="rounded-xl border border-gray-800 bg-gray-900/70 p-4 text-xs leading-relaxed text-gray-300">
              Nenhuma música chegou a ser reproduzida nesta festa. Ela será
              encerrada normalmente sem criar uma playlist na sua Biblioteca.
            </div>
          )}

          <p className="rounded-xl border border-gray-800 bg-gray-900/70 p-3 text-xs leading-relaxed text-gray-300">
            As fotos aprovadas ficam no álbum da festa. As que ainda estiverem
            pendentes serão descartadas ao encerrar.
          </p>

          {error && (
            <p
              role="alert"
              className="rounded-xl border border-red-500/30 bg-red-500/10 p-3 text-xs text-red-300"
            >
              {error}
            </p>
          )}

          <div className="flex flex-col-reverse gap-3 pt-2 sm:flex-row sm:justify-end">
            <button
              type="button"
              onClick={onClose}
              disabled={closing}
              className="cursor-pointer rounded-xl border border-gray-700 px-4 py-2.5 text-sm font-medium text-gray-200 transition hover:bg-gray-800 disabled:cursor-not-allowed disabled:opacity-50"
            >
              Cancelar
            </button>
            <button
              type="submit"
              disabled={closing}
              className="cursor-pointer rounded-xl bg-fuchsia-600 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-fuchsia-500 disabled:cursor-wait disabled:opacity-60"
            >
              {closing
                ? "Encerrando..."
                : playedCount > 0
                  ? "Encerrar e salvar playlist"
                  : "Encerrar festa"}
            </button>
          </div>
        </form>
      </section>
    </div>
  );
}
