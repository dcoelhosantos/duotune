import {
  FiHeadphones,
  FiHome,
  FiUsers,
  FiLayers,
  FiImage,
  FiGift,
  FiRadio,
} from "react-icons/fi";
import { Link, NavLink } from "react-router-dom";
import { frameworkInstance } from "../framework/instance";
import { useRoom } from "../room/RoomContext";

export default function Sidebar() {
  const { info, snapshot, joined } = useRoom();
  const { brand, features, isDuoTune, isPartyTune } = frameworkInstance;
  const partnerWaiting =
    isDuoTune &&
    !joined &&
    info &&
    snapshot?.onlineUserIds.some((id) => id !== info.currentUserId);

  return (
    <aside className="w-16 shrink-0 bg-gray-950 border-r border-gray-900 flex flex-col h-full p-3 md:w-64 md:p-6">
      <div className="mb-10">
        <div className="text-xl md:text-3xl font-bold text-white">
          <span className="md:hidden" aria-label={brand.name}>
            {brand.shortInitial}
            <span className="text-fuchsia-500">.</span>
          </span>
          <span className="hidden md:inline">
            {brand.prefix}
            <span className="text-fuchsia-500">{brand.suffix}</span>
          </span>
        </div>
        {isPartyTune && (
          <span className="hidden md:inline-flex mt-2 items-center gap-1.5 rounded-full border border-fuchsia-500/30 bg-fuchsia-500/10 px-2.5 py-0.5 text-[11px] font-semibold uppercase tracking-wider text-fuchsia-300">
            <FiRadio size={12} /> Painel da Festa
          </span>
        )}
      </div>

      <nav className="space-y-4 flex-1">
        <Link
          to="/"
          className="flex items-center gap-4 text-gray-300 hover:text-white transition-colors font-medium"
        >
          <FiHome size={24} className="shrink-0" />{" "}
          <span className="sr-only md:not-sr-only">Início</span>
        </Link>
        <div className="border-t border-gray-800 pt-6 mt-7 space-y-1">
          <p className="sr-only md:not-sr-only md:mb-4 text-xs font-semibold uppercase tracking-widest text-gray-500">
            {brand.sectionTitle}
          </p>
          <NavLink
            to="/sala"
            title={
              partnerWaiting
                ? "Seu Duo está esperando na sala"
                : brand.roomLabel
            }
            className={({ isActive }) =>
              `flex items-center gap-4 rounded-xl px-3 py-3 -mx-3 font-medium transition-colors ${isActive ? "bg-fuchsia-500/10 text-fuchsia-300" : "text-gray-300 hover:bg-gray-900 hover:text-white"}`
            }
          >
            <span className="relative shrink-0">
              <FiHeadphones size={24} />
              {partnerWaiting && (
                <span
                  aria-hidden="true"
                  className="absolute -right-1 -top-1 h-2.5 w-2.5 rounded-full bg-emerald-400 motion-safe:animate-pulse"
                />
              )}
            </span>
            <span className="sr-only md:not-sr-only">
              {brand.roomLabel}
              {partnerWaiting && (
                <span className="mt-1 block text-xs text-emerald-300">
                  Seu Duo está esperando
                </span>
              )}
              {isPartyTune && joined && (
                <span className="mt-1 block text-xs text-emerald-300">
                  Cabine conectada
                </span>
              )}
            </span>
          </NavLink>

          {features.musicalMatch && (
            <NavLink
              to="/match"
              title="Match Musical"
              className={({ isActive }) =>
                `flex items-center gap-4 rounded-xl px-3 py-3 -mx-3 font-medium transition-colors ${isActive ? "bg-fuchsia-500/10 text-fuchsia-300" : "text-gray-300 hover:bg-gray-900 hover:text-white"}`
              }
            >
              <FiUsers size={24} className="shrink-0" />
              <span className="sr-only md:not-sr-only">Match Musical</span>
            </NavLink>
          )}

          {features.playlistFusion && (
            <NavLink
              to="/fusion"
              title="Playlist Fusion"
              className={({ isActive }) =>
                `flex items-center gap-4 rounded-xl px-3 py-3 -mx-3 font-medium transition-colors ${isActive ? "bg-fuchsia-500/10 text-fuchsia-300" : "text-gray-300 hover:bg-gray-900 hover:text-white"}`
              }
            >
              <FiLayers size={24} className="shrink-0" />
              <span className="sr-only md:not-sr-only">Playlist Fusion</span>
            </NavLink>
          )}

          {features.memoryAlbum && (
            <NavLink
              to="/memorias"
              title={brand.albumLabel}
              className={({ isActive }) =>
                `flex items-center gap-4 rounded-xl px-3 py-3 -mx-3 font-medium transition-colors ${isActive ? "bg-fuchsia-500/10 text-fuchsia-300" : "text-gray-300 hover:bg-gray-900 hover:text-white"}`
              }
            >
              <FiImage size={24} className="shrink-0" />
              <span className="sr-only md:not-sr-only">{brand.albumLabel}</span>
            </NavLink>
          )}

          {features.trackDedication && (
            <NavLink
              to="/dedicacoes"
              title="Dedicatórias"
              className={({ isActive }) =>
                `flex items-center gap-4 rounded-xl px-3 py-3 -mx-3 font-medium transition-colors ${isActive ? "bg-fuchsia-500/10 text-fuchsia-300" : "text-gray-300 hover:bg-gray-900 hover:text-white"}`
              }
            >
              <FiGift size={24} className="shrink-0" />
              <span className="sr-only md:not-sr-only">Dedicatórias</span>
            </NavLink>
          )}

          {features.guestAccess && (
            <NavLink
              to="/festa/entrar"
              title="Entrada de Convidados"
              className={({ isActive }) =>
                `flex items-center gap-4 rounded-xl px-3 py-3 -mx-3 font-medium transition-colors ${isActive ? "bg-fuchsia-500/10 text-fuchsia-300" : "text-gray-300 hover:bg-gray-900 hover:text-white"}`
              }
            >
              <FiUsers size={24} className="shrink-0" />
              <span className="sr-only md:not-sr-only">
                Entrada de Convidados
              </span>
            </NavLink>
          )}
        </div>
      </nav>
    </aside>
  );
}
