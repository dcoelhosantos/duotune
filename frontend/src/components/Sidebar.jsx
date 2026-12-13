import {
  FiHeadphones,
  FiHeart,
  FiHome,
  FiUsers,
  FiLayers,
  FiImage,
  FiGift,
} from "react-icons/fi";
import { Link, NavLink } from "react-router-dom";
import { useFrameworkInstance } from "../framework/instance";
import { useRoom } from "../room/RoomContext";

export default function Sidebar() {
  const { info, snapshot, joined } = useRoom();
  const { brand, features, isDuoTune, isPartyTune, isMultiTune } =
    useFrameworkInstance();
  const partnerWaiting =
    isDuoTune &&
    !joined &&
    info &&
    snapshot?.onlineUserIds.some((id) => id !== info.currentUserId);
  const groupWaitingCount =
    isMultiTune && !joined && info
      ? (snapshot?.onlineUserIds || []).filter(
          (id) => id !== info.currentUserId,
        ).length
      : 0;
  const groupWaiting = groupWaitingCount > 0;
  const hasWaiting = partnerWaiting || groupWaiting;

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

          {features.groupManagement && (
            <NavLink
              to="/grupo"
              title={brand.groupLabel}
              className={({ isActive }) =>
                `flex items-center gap-4 rounded-xl px-3 py-3 -mx-3 font-medium transition-colors ${isActive ? "bg-fuchsia-500/10 text-fuchsia-300" : "text-gray-300 hover:bg-gray-900 hover:text-white"}`
              }
            >
              <FiUsers size={24} className="shrink-0" />
              <span className="sr-only md:not-sr-only">{brand.groupLabel}</span>
            </NavLink>
          )}

          <NavLink
            to="/sala"
            title={
              partnerWaiting
                ? "Seu Duo está esperando na sala"
                : groupWaiting
                  ? groupWaitingCount === 1
                    ? "1 amigo está esperando na sala"
                    : `${groupWaitingCount} amigos estão esperando na sala`
                  : brand.roomLabel
            }
            className={({ isActive }) =>
              `flex items-center gap-4 rounded-xl px-3 py-3 -mx-3 font-medium transition-colors ${isActive ? "bg-fuchsia-500/10 text-fuchsia-300" : "text-gray-300 hover:bg-gray-900 hover:text-white"}`
            }
          >
            <span className="relative shrink-0">
              <FiHeadphones size={24} />
              {hasWaiting && (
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
              {groupWaiting && (
                <span className="mt-1 block text-xs text-emerald-300">
                  {groupWaitingCount === 1
                    ? "1 amigo na sala"
                    : `${groupWaitingCount} amigos na sala`}
                </span>
              )}
              {isPartyTune && joined && (
                <span className="mt-1 block text-xs text-emerald-300">
                  Cabine conectada
                </span>
              )}
              {isMultiTune && joined && (
                <span className="mt-1 block text-xs text-emerald-300">
                  Na sala do grupo
                </span>
              )}
            </span>
          </NavLink>

          {features.musicalMatch && (
            <NavLink
              to="/match"
              title={isMultiTune ? "Match Musical Coletivo" : brand.matchLabel}
              className={({ isActive }) =>
                `flex items-center gap-4 rounded-xl px-3 py-3 -mx-3 font-medium transition-colors ${isActive ? "bg-fuchsia-500/10 text-fuchsia-300" : "text-gray-300 hover:bg-gray-900 hover:text-white"}`
              }
            >
              {isMultiTune ? (
                <FiHeart size={24} className="shrink-0" />
              ) : (
                <FiUsers size={24} className="shrink-0" />
              )}
              <span className="sr-only md:not-sr-only">
                {isMultiTune ? "Match do Grupo" : "Match Musical"}
              </span>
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
        </div>
      </nav>
    </aside>
  );
}
