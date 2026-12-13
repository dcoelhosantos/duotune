import { useEffect, useState } from "react";
import {
  FiArrowLeft,
  FiClock,
  FiEdit2,
  FiGlobe,
  FiList,
  FiLock,
  FiMoreVertical,
  FiMusic,
  FiPause,
  FiPlay,
  FiPlus,
  FiTrash2,
  FiGift,
} from "react-icons/fi";
import { Link, useNavigate, useParams } from "react-router-dom";
import AddToPlaylistModal from "../components/AddToPlaylistModal";
import EditPlaylistModal from "../components/EditPlaylistModal";
import PlaylistConfirmationModal from "../components/PlaylistConfirmationModal";
import { playlistApi } from "../playlists/api";
import { useRoom } from "../room/RoomContext";
import RoomPlaylists from "../room/RoomPlaylists";
import { useSpotify } from "../spotify/SpotifyContext";
import DedicateTrackModal from "../components/DedicateTrackModal";
import { useFrameworkInstance } from "../framework/instance";

export default function PlaylistDetails() {
  const { features, isPartyTune, isMultiTune } = useFrameworkInstance();
  const { id } = useParams();
  const navigate = useNavigate();
  const { status: roomStatus } = useRoom();
  const roomConnected = roomStatus === "connected";
  const canAddDirectlyToQueue = !isMultiTune;
  const [showRoomPlaylist, setShowRoomPlaylist] = useState(false);
  const {
    playPlaylist,
    playTrack,
    activePlaylistId,
    currentTrack,
    isPlaying,
    busy,
  } = useSpotify();
  const activePlaylist = String(activePlaylistId) === id;

  const [playlist, setPlaylist] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const [playlistMenuOpen, setPlaylistMenuOpen] = useState(false);
  const [trackMenuOpenId, setTrackMenuOpenId] = useState(null);
  const [trackForModal, setTrackForModal] = useState(null);
  const [isEditing, setIsEditing] = useState(false); 
  const [trackForDedication, setTrackForDedication] = useState(null);
  const [showDeleteModal, setShowDeleteModal] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState("");
  const [trackToRemove, setTrackToRemove] = useState(null);
  const [removing, setRemoving] = useState(false);
  const [removeError, setRemoveError] = useState("");
  const [togglingVisibility, setTogglingVisibility] = useState(false);
  const [visibilityError, setVisibilityError] = useState("");

  const storedUser = JSON.parse(localStorage.getItem("user") || "{}");

  const isOwner =
    playlist && storedUser.id
      ? String(playlist.ownerId) === String(storedUser.id)
      : false;

  useEffect(() => {
    let active = true;
    playlistApi(`/${id}`)
      .then((data) => {
        if (active) setPlaylist(data);
      })
      .catch((err) => {
        if (active) {
          setError(err.message);
          if (err.status === 403 || err.status === 404) navigate("/");
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [id, navigate]);

  const handleRemoveTrack = async () => {
    if (!trackToRemove || removing || !isOwner) return;
    const trackSpotifyId = trackToRemove.trackSpotifyId;
    setRemoving(true);
    setRemoveError("");
    try {
      await playlistApi(`/${id}/tracks/${trackSpotifyId}`, {
        method: "DELETE",
      });
      setPlaylist((prev) => ({
        ...prev,
        tracks: prev.tracks.filter((t) => t.trackSpotifyId !== trackSpotifyId),
      }));
      setTrackToRemove(null);
    } catch (err) {
      setRemoveError(err.message || "Não foi possível remover a música. Tente novamente.");
    } finally {
      setRemoving(false);
    }
  };

  const handleDeletePlaylist = async () => {
    if (deleting || !isOwner) return;
    setDeleting(true);
    setDeleteError("");
    try {
      await playlistApi(`/${id}`, { method: "DELETE" });
      navigate("/");
    } catch (err) {
      setDeleteError(err.message || "Não foi possível excluir a playlist. Tente novamente.");
    } finally {
      setDeleting(false);
    }
  };

  const handleToggleVisibility = async () => {
    if (!playlist || !isOwner || togglingVisibility) return;
    const nextIsPublic = playlist.isPublic === false;
    setTogglingVisibility(true);
    setVisibilityError("");
    try {
      const updated = await playlistApi(`/${id}/visibility`, {
        method: "PUT",
        body: JSON.stringify({ isPublic: nextIsPublic }),
      });
      setPlaylist((prev) =>
        prev
          ? {
              ...prev,
              isPublic:
                updated?.isPublic !== undefined
                  ? updated.isPublic
                  : nextIsPublic,
            }
          : prev,
      );
    } catch (err) {
      setVisibilityError(
        err.message || "Não foi possível alterar a visibilidade da playlist.",
      );
    } finally {
      setTogglingVisibility(false);
    }
  };

  const closeMenus = () => {
    setPlaylistMenuOpen(false);
    setTrackMenuOpenId(null);
  };

  if (loading)
    return <div className="text-gray-400 p-8">Carregando playlist...</div>;
  if (error) return <div className="text-red-400 p-8">{error}</div>;
  if (!playlist) return null;

  const coverImage =
    playlist.tracks.length > 0 ? playlist.tracks[0].imageUrl : null;

  return (
    <div className="relative pb-10">
      {(playlistMenuOpen || trackMenuOpenId) && (
        <div className="fixed inset-0 z-40" onClick={closeMenus}></div>
      )}

      <div className="w-full bg-linear-to-b from-fuchsia-900/40 to-gray-950 border-b border-gray-800/50">
        <div className="max-w-7xl mx-auto px-6 pt-6">
          <Link
            to="/"
            aria-label="Voltar para a biblioteca"
            className="inline-flex items-center gap-2 text-sm hover:text-gray-400 transition-colors"
          >
            <FiArrowLeft size={24} aria-hidden="true" /> Voltar para a
            biblioteca
          </Link>
        </div>
        <div className="max-w-7xl mx-auto px-6 pt-6 pb-8 flex flex-col md:flex-row items-center md:items-end gap-8 relative">
          <div className="w-64 h-64 bg-gray-800 shadow-2xl rounded-md flex items-center justify-center shrink-0 overflow-hidden relative group">
            {coverImage ? (
              <img
                src={coverImage}
                alt="Capa da Playlist"
                className="w-full h-full object-cover transition-transform duration-500 group-hover:scale-105"
              />
            ) : (
              <FiMusic className="text-gray-600 text-6xl" />
            )}
          </div>

          <div className="flex flex-col gap-3 w-full min-w-0">
            {features.publicPrivatePlaylists ? (
              <div className="flex flex-wrap items-center gap-2">
                {playlist.isPublic === false ? (
                  <span className="inline-flex items-center gap-1.5 rounded-full border border-amber-400/30 bg-amber-500/15 px-3 py-1 text-xs font-semibold text-amber-200">
                    <FiLock size={13} aria-hidden="true" /> Playlist Privada ·
                    Apenas você vê
                  </span>
                ) : (
                  <span className="inline-flex items-center gap-1.5 rounded-full border border-emerald-400/30 bg-emerald-500/15 px-3 py-1 text-xs font-semibold text-emerald-200">
                    <FiGlobe size={13} aria-hidden="true" /> Playlist Pública ·
                    Visível para o grupo
                  </span>
                )}
              </div>
            ) : (
              <p className="text-sm font-semibold text-gray-300 uppercase tracking-wider">
                Playlist Pública
              </p>
            )}
            <h1
              className="text-5xl md:text-6xl font-bold text-white truncate pb-2 leading-[1.15]"
              title={playlist.name}
            >
              {playlist.name}
            </h1>

            {playlist.description && (
              <p
                className="text-gray-300 text-sm mt-1 max-w-2xl line-clamp-2"
                title={playlist.description}
              >
                {playlist.description}
              </p>
            )}

            <p className="text-gray-400 text-sm mt-2">
              {features.publicPrivatePlaylists && playlist.ownerName && (
                <>
                  Por <span className="text-gray-200 font-medium">{playlist.ownerName}</span> •{" "}
                </>
              )}
              Criada em{" "}
              {new Date(playlist.createdAt).toLocaleDateString("pt-BR")} •{" "}
              {playlist.tracks.length}{" "}
              {playlist.tracks.length === 1 ? "música" : "músicas"}
            </p>

            {visibilityError && (
              <p role="alert" className="text-sm text-red-300">
                {visibilityError}
              </p>
            )}

            <div className="flex flex-wrap items-center gap-4 mt-4">
              <button
                onClick={() =>
                  activePlaylist && currentTrack
                    ? playTrack(currentTrack)
                    : playPlaylist(playlist)
                }
                aria-label={
                  activePlaylist && isPlaying
                    ? "Pausar playlist"
                    : "Reproduzir playlist"
                }
                disabled={busy || playlist.tracks.length === 0}
                className="w-14 h-14 bg-white text-black rounded-full flex items-center justify-center hover:scale-105 transition-transform disabled:opacity-50 disabled:cursor-not-allowed shadow-xl cursor-pointer"
              >
                {activePlaylist && isPlaying ? (
                  <FiPause size={24} />
                ) : (
                  <FiPlay size={24} className="fill-black ml-1" />
                )}
              </button>

              {isOwner && features.publicPrivatePlaylists && (
                <button
                  type="button"
                  disabled={togglingVisibility}
                  onClick={handleToggleVisibility}
                  className="inline-flex items-center gap-2 rounded-full border border-gray-600 bg-gray-900/80 px-4 py-2 text-xs font-semibold text-gray-100 transition hover:border-fuchsia-400 hover:text-white disabled:cursor-wait disabled:opacity-50 cursor-pointer"
                >
                  {playlist.isPublic === false ? (
                    <>
                      <FiGlobe size={14} className="text-emerald-400" aria-hidden="true" />
                      {togglingVisibility ? "Atualizando..." : "Tornar pública"}
                    </>
                  ) : (
                    <>
                      <FiLock size={14} className="text-amber-300" aria-hidden="true" />
                      {togglingVisibility ? "Atualizando..." : "Tornar privada"}
                    </>
                  )}
                </button>
              )}

              {isOwner && (
                <button
                  onClick={() => setIsEditing(true)}
                  aria-label="Editar detalhes da playlist"
                  className="w-10 h-10 rounded-full border border-gray-500 text-white flex items-center justify-center hover:bg-gray-800 transition-colors cursor-pointer"
                >
                  <FiEdit2 size={18} />
                </button>
              )}

              {(isOwner || canAddDirectlyToQueue) && (
                <div className="relative z-50">
                  <button
                    onClick={() => setPlaylistMenuOpen(!playlistMenuOpen)}
                    aria-label="Mais opções da playlist"
                    className="w-10 h-10 rounded-full text-white flex items-center justify-center hover:bg-gray-800 transition-colors cursor-pointer"
                  >
                    <FiMoreVertical size={24} />
                  </button>

                  {playlistMenuOpen && (
                    <div className="absolute left-0 mt-2 w-56 bg-gray-900 border border-gray-700 rounded-lg shadow-xl py-2 text-sm text-gray-300">
                      {isOwner && (
                        <Link
                          to="/buscar"
                          state={{ autoFocus: true }}
                          className="w-full flex items-center gap-3 px-4 py-3 hover:bg-gray-800 transition-colors text-left cursor-pointer"
                        >
                          <FiPlus size={18} /> Adicionar músicas
                        </Link>
                      )}

                      {canAddDirectlyToQueue && (
                        <>
                          <button
                            type="button"
                            disabled={!roomConnected}
                            title={
                              roomConnected
                                ? "Selecionar músicas para a sala"
                                : isPartyTune
                                  ? "Inicie uma festa para adicionar músicas à fila"
                                  : "Entre na sala musical para adicionar músicas à fila"
                            }
                            aria-haspopup="dialog"
                            onClick={() => {
                              setPlaylistMenuOpen(false);
                              setShowRoomPlaylist(true);
                            }}
                            className="w-full flex items-center gap-3 px-4 py-3 enabled:hover:bg-gray-800 transition-colors text-left cursor-pointer disabled:cursor-not-allowed disabled:opacity-40"
                          >
                            <FiList size={18} /> Adicionar à fila
                          </button>

                          {!roomConnected && (
                            <p className="px-4 pb-2 text-xs text-gray-400">
                              {isPartyTune
                                ? "Inicie uma festa para adicionar músicas."
                                : "Entre na sala musical para adicionar músicas."}
                            </p>
                          )}
                        </>
                      )}

                      {isOwner && (
                        <>
                          <div className="h-px bg-gray-700 my-1"></div>
                          <button
                            onClick={() => {
                              setPlaylistMenuOpen(false);
                              setDeleteError("");
                              setShowDeleteModal(true);
                            }}
                            className="w-full flex items-center gap-3 px-4 py-3 hover:bg-gray-800 transition-colors text-left text-red-400 cursor-pointer"
                          >
                            <FiTrash2 size={18} /> Excluir playlist
                          </button>
                        </>
                      )}
                    </div>
                  )}
                </div>
              )}
            </div>
          </div>
        </div>
      </div>

      {/* LISTAGEM DE MÚSICAS */}
      <div className="max-w-7xl mx-auto px-6 mt-6">
        <div className="grid grid-cols-[16px_minmax(0,1fr)_120px_40px] gap-4 px-4 py-2 text-sm text-gray-400 border-b border-gray-800 mb-4">
          <div className="text-center">#</div>
          <div>Título</div>
          <div className="flex items-center gap-1">
            <FiClock /> Adicionada
          </div>
          <div></div>
        </div>

        {playlist.tracks.length === 0 ? (
          <div className="text-center text-gray-400 py-20 space-y-6">
            <p className="text-lg">Esta playlist ainda não tem músicas.</p>
            {isOwner && (
              <Link
                to="/buscar"
                state={{ autoFocus: true }}
                className="w-full flex items-center gap-3 px-4 py-3 hover:bg-gray-800 transition-colors text-left cursor-pointer"
              >
                <FiPlus size={18} /> Buscar Músicas
              </Link>
            )}
          </div>
        ) : (
          <div className="space-y-1">
            {playlist.tracks.map((track, index) => (
              <div
                key={track.trackSpotifyId}
                className="grid grid-cols-[16px_minmax(0,1fr)_120px_40px] gap-4 items-center px-4 py-3 hover:bg-gray-800/60 rounded-lg group transition-colors relative"
              >
                <button
                  onClick={() =>
                    activePlaylist && currentTrack?.id === track.trackSpotifyId
                      ? playTrack(currentTrack)
                      : playPlaylist(playlist, index)
                  }
                  disabled={busy}
                  aria-label={`${activePlaylist && currentTrack?.id === track.trackSpotifyId && isPlaying ? "Pausar" : "Reproduzir"} ${track.title || "música"}`}
                  className="text-fuchsia-300 hover:text-white disabled:opacity-40"
                >
                  {activePlaylist &&
                  currentTrack?.id === track.trackSpotifyId &&
                  isPlaying ? (
                    <FiPause />
                  ) : (
                    <FiPlay />
                  )}
                </button>

                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-10 h-10 bg-gray-800 rounded shrink-0 overflow-hidden flex items-center justify-center">
                    {track.imageUrl ? (
                      <img
                        src={track.imageUrl}
                        alt={track.title || "Capa"}
                        className="w-full h-full object-cover"
                      />
                    ) : (
                      <FiMusic className="text-gray-500 text-lg" />
                    )}
                  </div>

                  <div className="truncate">
                    <p
                      className="font-semibold text-white truncate"
                      title={track.title}
                    >
                      {track.title || `Faixa ID: ${track.trackSpotifyId}`}
                    </p>
                    <p
                      className="text-xs text-gray-400 truncate"
                      title={track.artist}
                    >
                      {track.artist || "Artista Desconhecido"}
                    </p>
                  </div>
                </div>

                <div className="text-sm text-gray-400 truncate">
                  {new Date(track.addedAt).toLocaleDateString("pt-BR")}
                </div>

                <div className="flex justify-end relative z-50">
                  <button
                    onClick={() =>
                      setTrackMenuOpenId(
                        trackMenuOpenId === track.trackSpotifyId
                          ? null
                          : track.trackSpotifyId,
                      )
                    }
                    className="p-2 text-gray-400 hover:text-white opacity-0 group-hover:opacity-100 transition-all cursor-pointer"
                  >
                    <FiMoreVertical size={20} />
                  </button>

                  {trackMenuOpenId === track.trackSpotifyId && (
                    <div className="absolute right-8 top-0 mt-2 w-56 bg-gray-900 border border-gray-700 rounded-lg shadow-xl py-2 text-sm text-gray-300">
                      <button
                        onClick={() => {
                          setTrackForModal({
                            id: track.trackSpotifyId,
                            title: track.title,
                            artist: track.artist,
                            imageUrl: track.imageUrl,
                          });
                          setTrackMenuOpenId(null);
                        }}
                        className="w-full flex items-center gap-3 px-4 py-3 hover:bg-gray-800 transition-colors text-left cursor-pointer"
                      >
                        <FiPlus size={18} /> Salvar na playlist
                      </button>

                      {features.trackDedication && (
                        <button
                          onClick={() => {
                            setTrackForDedication({
                              id: track.trackSpotifyId,
                              title: track.title,
                              artist: track.artist,
                              imageUrl: track.imageUrl,
                            });
                            setTrackMenuOpenId(null);
                          }}
                          className="w-full flex items-center gap-3 px-4 py-3 hover:bg-gray-800 transition-colors text-left text-fuchsia-400 cursor-pointer"
                        >
                          <FiGift size={18} /> Dedicar ao Duo
                        </button>
                      )}

                      {isOwner && (
                        <>
                          <div className="h-px bg-gray-700 my-1"></div>
                          <button
                            onClick={() => {
                              setTrackMenuOpenId(null);
                              setRemoveError("");
                              setTrackToRemove(track);
                            }}
                            className="w-full flex items-center gap-3 px-4 py-3 hover:bg-gray-800 transition-colors text-left text-red-400 cursor-pointer"
                          >
                            <FiTrash2 size={18} /> Remover da playlist
                          </button>
                        </>
                      )}
                    </div>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      {showDeleteModal && (
        <PlaylistConfirmationModal
          title="Excluir playlist?"
          confirmLabel="Sim, excluir playlist"
          pendingLabel="Excluindo..."
          pending={deleting}
          error={deleteError}
          onClose={() => {
            if (!deleting) setShowDeleteModal(false);
          }}
          onConfirm={handleDeletePlaylist}
        >
          Você está prestes a excluir a playlist{" "}
          <strong className="break-words text-fuchsia-400">{playlist.name}</strong>.
          Esta ação não pode ser desfeita.
        </PlaylistConfirmationModal>
      )}

      {trackToRemove && (
        <PlaylistConfirmationModal
          title="Remover música da playlist?"
          confirmLabel="Sim, remover música"
          pendingLabel="Removendo..."
          pending={removing}
          error={removeError}
          onClose={() => {
            if (!removing) setTrackToRemove(null);
          }}
          onConfirm={handleRemoveTrack}
        >
          Deseja remover{" "}
          <strong className="break-words text-fuchsia-400">{trackToRemove.title || "esta música"}</strong>{" "}
          da playlist <strong className="break-words text-fuchsia-400">{playlist.name}</strong>?
          Você pode adicioná-la novamente depois.
        </PlaylistConfirmationModal>
      )}

      {canAddDirectlyToQueue && showRoomPlaylist && (
        <RoomPlaylists
          key={id}
          initialPlaylist={playlist}
          onClose={() => setShowRoomPlaylist(false)}
        />
      )}

      {trackForModal && (
        <AddToPlaylistModal
          track={trackForModal}
          onClose={() => setTrackForModal(null)}
        />
      )}

      {trackForDedication && (
        <DedicateTrackModal
          track={trackForDedication}
          onClose={() => setTrackForDedication(null)}
        />
      )}

      {isEditing && (
        <EditPlaylistModal
          playlist={playlist}
          onClose={() => setIsEditing(false)}
          onSuccess={(updatedData) => {
            setPlaylist((prev) => ({ ...prev, ...updatedData }));
            setIsEditing(false);
          }}
        />
      )}
    </div>
  );
}
