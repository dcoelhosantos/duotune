import { useEffect, useState } from "react";
import { FiSearch, FiUsers, FiX } from "react-icons/fi";

function ParticipantAvatar({ member, online }) {
  return (
    <div className="relative shrink-0">
      <div className="flex h-10 w-10 items-center justify-center overflow-hidden rounded-full border border-gray-700 bg-gray-800 text-sm font-semibold text-fuchsia-200">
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
        className={`absolute bottom-0 right-0 h-2.5 w-2.5 rounded-full border-2 border-gray-950 ${online ? "bg-emerald-400" : "bg-gray-600"}`}
      />
    </div>
  );
}

export default function PartyGuestsModal({
  dj,
  djOnline,
  guests,
  joinCode,
  maxGuests = 32,
  onClose,
}) {
  const [filter, setFilter] = useState("");

  useEffect(() => {
    function handleKeyDown(event) {
      if (event.key === "Escape") onClose();
    }
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [onClose]);

  const normalized = filter.trim().toLowerCase();
  const visibleGuests = normalized
    ? guests.filter((guest) =>
        guest.name?.toLowerCase().includes(normalized),
      )
    : guests;

  return (
    <div
      className="fixed inset-0 z-50 grid place-items-center bg-black/75 p-4 backdrop-blur-sm"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <section
        role="dialog"
        aria-modal="true"
        aria-labelledby="party-guests-title"
        className="flex max-h-[82dvh] w-full max-w-md flex-col overflow-hidden rounded-2xl border border-gray-700 bg-gray-950 text-white shadow-2xl shadow-black/60"
      >
        <header className="flex items-start justify-between gap-4 border-b border-gray-800 p-5">
          <div className="flex items-center gap-3">
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
              <FiUsers size={18} />
            </span>
            <div>
              <h2 id="party-guests-title" className="text-base font-bold">
                Participantes da Festa
              </h2>
              <p className="mt-0.5 text-xs text-gray-400">
                {joinCode ? `${joinCode} · ` : ""}
                {guests.length}/{maxGuests}{" "}
                {guests.length === 1 ? "convidado" : "convidados"}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Fechar lista de convidados"
            className="cursor-pointer rounded-lg p-1.5 text-gray-400 transition hover:bg-gray-800 hover:text-white"
          >
            <FiX size={18} />
          </button>
        </header>

        <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-5">
          {dj && (
            <div>
              <p className="mb-2 text-[11px] font-semibold uppercase tracking-wider text-gray-500">
                Host
              </p>
              <div className="flex items-center gap-3 rounded-xl border border-fuchsia-500/20 bg-fuchsia-500/5 px-3 py-2.5">
                <ParticipantAvatar member={dj} online={djOnline} />
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-semibold text-white">
                    {dj.name} (você)
                  </p>
                  <p className="text-xs text-fuchsia-300">DJ da festa</p>
                </div>
              </div>
            </div>
          )}

          <div>
            <div className="mb-2 flex items-center justify-between">
              <p className="text-[11px] font-semibold uppercase tracking-wider text-gray-500">
                Convidados conectados
              </p>
              <span className="text-xs text-gray-500">{guests.length}</span>
            </div>

            {guests.length > 0 && (
              <div className="relative mb-3">
                <FiSearch
                  size={14}
                  className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-gray-500"
                />
                <input
                  type="text"
                  value={filter}
                  onChange={(event) => setFilter(event.target.value)}
                  placeholder="Filtrar convidado por nome..."
                  aria-label="Filtrar convidado por nome"
                  maxLength={100}
                  className="w-full rounded-xl border border-gray-800 bg-gray-900 py-2 pl-9 pr-3 text-xs text-white outline-none transition focus:border-fuchsia-500"
                />
              </div>
            )}

            {guests.length === 0 ? (
              <p className="rounded-xl border border-dashed border-gray-800 bg-gray-900/50 p-4 text-center text-xs text-gray-400">
                Nenhum convidado entrou ainda. Compartilhe o código da festa
                para convidar pessoas.
              </p>
            ) : visibleGuests.length === 0 ? (
              <p className="py-4 text-center text-xs text-gray-400">
                Nenhum convidado encontrado para &ldquo;{filter.trim()}&rdquo;.
              </p>
            ) : (
              <ul className="space-y-2">
                {visibleGuests.map((guest, index) => (
                  <li
                    key={`${guest.name}-${index}`}
                    className="flex items-center gap-3 rounded-xl border border-gray-800/80 bg-gray-900/60 px-3 py-2"
                  >
                    <ParticipantAvatar member={guest} online={true} />
                    <div className="min-w-0 flex-1">
                      <p className="truncate text-sm font-medium text-white">
                        {guest.name}
                      </p>
                      <p className="text-xs text-emerald-400">
                        Convidado na festa
                      </p>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>
      </section>
    </div>
  );
}
