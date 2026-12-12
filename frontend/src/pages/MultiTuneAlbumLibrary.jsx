import { useEffect, useRef, useState } from "react";
import {
  FiArrowLeft,
  FiCalendar,
  FiImage,
  FiMessageCircle,
  FiPlus,
  FiSend,
  FiUpload,
  FiX,
} from "react-icons/fi";
import DuoPageHeading from "../components/DuoPageHeading";
import {
  createMultiTuneAlbum,
  createMultiTunePhotoMessage,
  listMultiTuneAlbums,
  listMultiTuneAlbumPhotos,
  listMultiTunePhotoMessages,
  uploadMultiTuneAlbumPhoto,
} from "../multituneMemoryAlbumsApi";

const MAX_IMAGE_SIZE = 10 * 1024 * 1024;
const GROUP_UNAVAILABLE_CODES = new Set([
  "GROUP_NOT_FOUND",
  "GROUP_MIN_PARTICIPANTS_NOT_MET",
]);

function isGroupUnavailableError(error) {
  return GROUP_UNAVAILABLE_CODES.has(error?.code);
}

function formatDate(value) {
  if (!value) return "Data indisponível";
  return new Date(value).toLocaleDateString("pt-BR", {
    day: "numeric",
    month: "long",
    year: "numeric",
  });
}

function formatMessageDate(value) {
  if (!value) return "";
  return new Date(value).toLocaleString("pt-BR", {
    day: "numeric",
    month: "short",
    hour: "2-digit",
    minute: "2-digit",
  });
}

function AlbumCard({ album, onOpen }) {
  return (
    <button
      type="button"
      onClick={() => onOpen(album)}
      className="group cursor-pointer rounded-2xl border border-gray-800 bg-gray-950 p-5 text-left transition hover:border-fuchsia-500/50 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-fuchsia-400"
    >
      <div className="flex items-center justify-between gap-3">
        <span className="rounded-full border border-fuchsia-500/30 bg-fuchsia-500/10 px-3 py-1 text-xs font-semibold text-fuchsia-300">
          Álbum do grupo
        </span>
        <span className="inline-flex items-center gap-1 text-xs text-gray-400">
          <FiCalendar aria-hidden="true" /> {formatDate(album.createdAt)}
        </span>
      </div>
      <div className="mt-5 flex h-36 items-center justify-center rounded-xl border border-gray-800 bg-gradient-to-br from-purple-950/60 via-gray-900 to-gray-950 text-fuchsia-400">
        <div className="text-center">
          <FiImage size={32} className="mx-auto mb-2 opacity-80" />
          <p className="text-sm text-gray-300">Abrir fotos e conversas</p>
        </div>
      </div>
      <h2 className="mt-4 text-xl font-bold text-white group-hover:text-fuchsia-200">
        {album.name}
      </h2>
      <p className="mt-1 text-xs text-gray-500">
        Criado por {album.createdByName || "integrante do grupo"}
      </p>
    </button>
  );
}

function PhotoConversation({ albumId, photo }) {
  const [isOpen, setIsOpen] = useState(false);
  const [messages, setMessages] = useState([]);
  const [loading, setLoading] = useState(false);
  const [sending, setSending] = useState(false);
  const [draft, setDraft] = useState("");
  const [error, setError] = useState("");

  useEffect(() => {
    if (!isOpen) return undefined;
    const controller = new AbortController();
    listMultiTunePhotoMessages(albumId, photo.id, controller.signal)
      .then((items) => {
        if (!controller.signal.aborted) {
          setMessages(items || []);
        }
      })
      .catch((requestError) => {
        if (!controller.signal.aborted && requestError.name !== "AbortError") {
          setError(requestError.message);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [albumId, isOpen, photo.id]);

  async function sendMessage(event) {
    event.preventDefault();
    const content = draft.trim();
    if (!content || sending) return;
    setSending(true);
    setError("");
    try {
      const created = await createMultiTunePhotoMessage(
        albumId,
        photo.id,
        content,
      );
      setMessages((items) => [...items, created]);
      setDraft("");
    } catch (requestError) {
      setError(requestError.message);
    } finally {
      setSending(false);
    }
  }

  return (
    <div className="border-t border-gray-800">
      <button
        type="button"
        aria-expanded={isOpen}
        aria-controls={`photo-conversation-${photo.id}`}
        onClick={() => {
          if (!isOpen) {
            setLoading(true);
            setError("");
          }
          setIsOpen(!isOpen);
        }}
        className="flex w-full cursor-pointer items-center justify-between gap-3 px-4 py-3 text-left text-sm font-medium text-fuchsia-200 transition hover:bg-gray-900"
      >
        <span className="inline-flex items-center gap-2">
          <FiMessageCircle aria-hidden="true" /> Conversa desta foto
        </span>
        <span className="text-xs text-gray-400">
          {isOpen ? "Fechar" : "Abrir"}
        </span>
      </button>

      {isOpen && (
        <section
          id={`photo-conversation-${photo.id}`}
          aria-label={`Conversa da foto enviada por ${photo.uploadedByName || "integrante"}`}
          className="space-y-3 px-4 pb-4"
        >
          {error && (
            <p role="alert" className="text-sm text-red-300">
              {error}
            </p>
          )}
          {loading ? (
            <p role="status" className="py-3 text-sm text-gray-400">
              Carregando conversa...
            </p>
          ) : messages.length === 0 && !error ? (
            <p className="py-2 text-sm text-gray-500">
              Ainda não há mensagens. Comece a conversa sobre esta foto.
            </p>
          ) : (
            <ol className="max-h-64 space-y-3 overflow-y-auto pr-1">
              {messages.map((message) => (
                <li
                  key={message.id}
                  className="rounded-xl border border-gray-800 bg-gray-900/70 px-3 py-2"
                >
                  <div className="flex items-baseline justify-between gap-3">
                    <span className="truncate text-xs font-semibold text-gray-200">
                      {message.authorName || "Integrante"}
                    </span>
                    <time
                      dateTime={message.createdAt}
                      className="shrink-0 text-[11px] text-gray-500"
                    >
                      {formatMessageDate(message.createdAt)}
                    </time>
                  </div>
                  <p className="mt-1 whitespace-pre-wrap break-words text-sm text-gray-300">
                    {message.content}
                  </p>
                </li>
              ))}
            </ol>
          )}

          <form onSubmit={sendMessage} className="flex items-end gap-2">
            <label className="min-w-0 flex-1">
              <span className="sr-only">Escreva uma mensagem sobre a foto</span>
              <textarea
                value={draft}
                onChange={(event) => setDraft(event.target.value)}
                maxLength={1000}
                rows={2}
                placeholder="Escreva uma mensagem..."
                className="w-full resize-y rounded-xl border border-gray-700 bg-gray-950 px-3 py-2 text-sm text-white placeholder:text-gray-500 focus:border-fuchsia-500 focus:outline-none"
              />
            </label>
            <button
              type="submit"
              disabled={!draft.trim() || sending}
              aria-label="Enviar mensagem"
              className="mb-0.5 inline-flex h-10 w-10 shrink-0 cursor-pointer items-center justify-center rounded-xl bg-fuchsia-600 text-white transition hover:bg-fuchsia-500 disabled:cursor-not-allowed disabled:opacity-50"
            >
              <FiSend aria-hidden="true" />
            </button>
          </form>
          <p className="text-right text-[11px] text-gray-500">
            {draft.length}/1000 caracteres
          </p>
        </section>
      )}
    </div>
  );
}

function PhotoCard({ albumId, photo }) {
  return (
    <article className="overflow-hidden rounded-2xl border border-gray-800 bg-gray-950">
      {photo.imageData ? (
        <img
          src={photo.imageData}
          alt={`Foto enviada por ${photo.uploadedByName || "integrante do grupo"}`}
          loading="lazy"
          className="aspect-[4/3] w-full bg-gray-900 object-cover"
        />
      ) : (
        <div className="flex aspect-[4/3] items-center justify-center bg-gray-900 text-gray-500">
          <FiImage size={36} aria-hidden="true" />
        </div>
      )}
      <div className="px-4 py-3">
        <p className="truncate text-sm font-medium text-gray-200">
          {photo.uploadedByName || "Integrante do grupo"}
        </p>
        <time
          dateTime={photo.createdAt}
          className="mt-1 block text-xs text-gray-500"
        >
          {formatDate(photo.createdAt)}
        </time>
      </div>
      <PhotoConversation albumId={albumId} photo={photo} />
    </article>
  );
}

export default function MultiTuneAlbumLibrary() {
  const [albums, setAlbums] = useState([]);
  const [selectedAlbum, setSelectedAlbum] = useState(null);
  const [photos, setPhotos] = useState([]);
  const [loadingAlbums, setLoadingAlbums] = useState(true);
  const [loadingPhotos, setLoadingPhotos] = useState(false);
  const [savingAlbum, setSavingAlbum] = useState(false);
  const [uploadingPhoto, setUploadingPhoto] = useState(false);
  const [showAlbumForm, setShowAlbumForm] = useState(false);
  const [albumName, setAlbumName] = useState("");
  const [error, setError] = useState("");
  const [groupUnavailable, setGroupUnavailable] = useState(false);
  const [notice, setNotice] = useState("");
  const [albumReload, setAlbumReload] = useState(0);
  const [photoReload, setPhotoReload] = useState(0);
  const photoInputRef = useRef(null);
  const activeAlbumIdRef = useRef(null);

  useEffect(() => {
    const controller = new AbortController();
    listMultiTuneAlbums(controller.signal)
      .then((items) => {
        if (!controller.signal.aborted) {
          setAlbums(items || []);
          setError("");
          setGroupUnavailable(false);
        }
      })
      .catch((requestError) => {
        if (!controller.signal.aborted && requestError.name !== "AbortError") {
          setError(requestError.message);
          if (isGroupUnavailableError(requestError)) {
            setGroupUnavailable(true);
            setShowAlbumForm(false);
          }
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoadingAlbums(false);
      });
    return () => controller.abort();
  }, [albumReload]);

  useEffect(() => {
    if (!selectedAlbum) return undefined;

    const controller = new AbortController();
    listMultiTuneAlbumPhotos(selectedAlbum.id, controller.signal)
      .then((items) => {
        if (!controller.signal.aborted) setPhotos(items || []);
      })
      .catch((requestError) => {
        if (!controller.signal.aborted && requestError.name !== "AbortError") {
          setError(requestError.message);
          if (isGroupUnavailableError(requestError)) {
            setGroupUnavailable(true);
            setShowAlbumForm(false);
          }
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoadingPhotos(false);
      });
    return () => controller.abort();
  }, [photoReload, selectedAlbum]);

  function openAlbum(album) {
    activeAlbumIdRef.current = album.id;
    setPhotos([]);
    setLoadingPhotos(true);
    setError("");
    setNotice("");
    setSelectedAlbum(album);
  }

  async function submitAlbum(event) {
    event.preventDefault();
    const name = albumName.trim();
    if (name.length < 2 || name.length > 100 || savingAlbum) return;
    setSavingAlbum(true);
    setError("");
    setNotice("");
    try {
      const created = await createMultiTuneAlbum(name);
      activeAlbumIdRef.current = created.id;
      setGroupUnavailable(false);
      setAlbums((items) => [...items, created]);
      setAlbumName("");
      setShowAlbumForm(false);
      setPhotos([]);
      setLoadingPhotos(true);
      setSelectedAlbum(created);
      setNotice("Álbum criado. Agora vocês podem adicionar fotos.");
    } catch (requestError) {
      setError(requestError.message);
      if (isGroupUnavailableError(requestError)) {
        setGroupUnavailable(true);
        setShowAlbumForm(false);
      }
    } finally {
      setSavingAlbum(false);
    }
  }

  async function addPhoto(event) {
    const image = event.target.files?.[0];
    event.target.value = "";
    if (!image || !selectedAlbum || uploadingPhoto) return;
    const albumId = selectedAlbum.id;
    const isSupportedImage =
      ["image/jpeg", "image/png"].includes(image.type) ||
      /\.(jpe?g|png)$/i.test(image.name);
    if (!isSupportedImage) {
      setError("Escolha uma imagem JPG ou PNG.");
      return;
    }
    if (image.size > MAX_IMAGE_SIZE) {
      setError("A imagem deve ter no máximo 10 MB.");
      return;
    }

    setUploadingPhoto(true);
    setError("");
    setNotice("");
    try {
      const created = await uploadMultiTuneAlbumPhoto(albumId, image);
      if (activeAlbumIdRef.current === albumId) {
        setPhotos((items) =>
          items.some((photo) => photo.id === created.id)
            ? items
            : [...items, created],
        );
        setNotice("Foto adicionada ao álbum.");
      }
    } catch (requestError) {
      if (activeAlbumIdRef.current === albumId) {
        setError(requestError.message);
        if (isGroupUnavailableError(requestError)) {
          setGroupUnavailable(true);
          setShowAlbumForm(false);
        }
      }
    } finally {
      setUploadingPhoto(false);
    }
  }

  function returnToAlbums() {
    activeAlbumIdRef.current = null;
    setPhotos([]);
    setLoadingPhotos(false);
    setSelectedAlbum(null);
    setError("");
    setNotice("");
  }

  return (
    <div className="mx-auto max-w-5xl space-y-7 pb-10">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <DuoPageHeading
          eyebrow="Memórias do grupo"
          title="Álbuns de Memórias"
          description="Guardem fotos especiais e conversem sobre cada lembrança."
        />
        {selectedAlbum ? (
          <button
            type="button"
            onClick={returnToAlbums}
            className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-gray-700 px-4 py-3 text-sm font-semibold text-gray-200 transition hover:bg-gray-900"
          >
            <FiArrowLeft aria-hidden="true" /> Voltar aos álbuns
          </button>
        ) : (
          !groupUnavailable && (
            <button
              type="button"
              disabled={loadingAlbums}
              onClick={() => {
                setShowAlbumForm((show) => !show);
                setError("");
              }}
              className="inline-flex cursor-pointer items-center gap-2 rounded-xl bg-fuchsia-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-fuchsia-500 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-fuchsia-400 disabled:cursor-wait disabled:opacity-50"
            >
              {showAlbumForm ? <FiX aria-hidden="true" /> : <FiPlus aria-hidden="true" />}
              {showAlbumForm ? "Cancelar" : "Criar álbum"}
            </button>
          )
        )}
      </header>

      {error && (
        <div
          role="alert"
          className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-red-500/30 bg-red-500/10 p-4 text-sm text-red-300"
        >
          <span>{error}</span>
          {!selectedAlbum && (
            <button
              type="button"
              onClick={() => {
                setError("");
                setLoadingAlbums(true);
                setAlbumReload((value) => value + 1);
              }}
              className="cursor-pointer font-semibold underline underline-offset-4"
            >
              Tentar novamente
            </button>
          )}
          {selectedAlbum && (
            <button
              type="button"
              onClick={() => {
                setError("");
                setLoadingPhotos(true);
                setPhotoReload((value) => value + 1);
              }}
              className="cursor-pointer font-semibold underline underline-offset-4"
            >
              Recarregar fotos
            </button>
          )}
        </div>
      )}
      {notice && (
        <p
          role="status"
          className="rounded-xl border border-emerald-500/30 bg-emerald-500/10 p-4 text-sm text-emerald-200"
        >
          {notice}
        </p>
      )}

      {!selectedAlbum && !groupUnavailable && showAlbumForm && (
        <form
          onSubmit={submitAlbum}
          className="space-y-4 rounded-2xl border border-gray-800 bg-gray-950 p-5"
        >
          <div>
            <label
              htmlFor="multitune-album-name"
              className="text-sm font-semibold text-white"
            >
              Nome do álbum
            </label>
            <p className="mt-1 text-sm text-gray-400">
              Ex.: Viagem de férias, Formatura, Nosso primeiro show.
            </p>
          </div>
          <div className="flex flex-col gap-3 sm:flex-row">
            <input
              id="multitune-album-name"
              value={albumName}
              onChange={(event) => setAlbumName(event.target.value)}
              minLength={2}
              maxLength={100}
              required
              placeholder="Dê um nome para este álbum"
              className="min-w-0 flex-1 rounded-xl border border-gray-700 bg-gray-900 px-4 py-3 text-sm text-white placeholder:text-gray-500 focus:border-fuchsia-500 focus:outline-none"
            />
            <button
              type="submit"
              disabled={albumName.trim().length < 2 || savingAlbum}
              className="inline-flex cursor-pointer items-center justify-center gap-2 rounded-xl bg-fuchsia-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-fuchsia-500 disabled:cursor-not-allowed disabled:opacity-50"
            >
              <FiPlus aria-hidden="true" />
              {savingAlbum ? "Criando..." : "Criar álbum"}
            </button>
          </div>
          <p className="text-right text-xs text-gray-500">
            {albumName.trim().length}/100 caracteres
          </p>
        </form>
      )}

      {selectedAlbum ? (
        <section className="space-y-5">
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div>
              <p className="text-xs font-semibold uppercase tracking-wider text-fuchsia-300">
                Álbum do grupo
              </p>
              <h2 className="mt-1 text-2xl font-bold text-white">
                {selectedAlbum.name}
              </h2>
              <p className="mt-1 flex items-center gap-2 text-sm text-gray-400">
                <FiCalendar aria-hidden="true" /> Criado em {formatDate(selectedAlbum.createdAt)}
              </p>
            </div>
            <div>
              <input
                ref={photoInputRef}
                type="file"
                accept="image/jpeg,image/png,.jpg,.jpeg,.png"
                onChange={addPhoto}
                className="sr-only"
                aria-label="Escolher foto para adicionar ao álbum"
              />
              <button
                type="button"
                onClick={() => photoInputRef.current?.click()}
                disabled={uploadingPhoto}
                className="inline-flex cursor-pointer items-center gap-2 rounded-xl bg-fuchsia-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-fuchsia-500 disabled:cursor-wait disabled:opacity-60"
              >
                <FiUpload aria-hidden="true" />
                {uploadingPhoto ? "Enviando foto..." : "Adicionar foto"}
              </button>
            </div>
          </div>

          {loadingPhotos ? (
            <p role="status" className="py-12 text-center text-gray-400">
              Carregando fotos...
            </p>
          ) : error && photos.length === 0 ? null : photos.length === 0 ? (
            <div className="rounded-2xl border border-gray-800 bg-gray-950 px-6 py-12 text-center">
              <FiImage className="mx-auto mb-3 text-gray-500" size={36} aria-hidden="true" />
              <h3 className="font-semibold text-gray-200">Este álbum ainda está vazio</h3>
              <p className="mt-2 text-sm text-gray-400">
                Adicione a primeira foto para começar a guardar as memórias do grupo.
              </p>
            </div>
          ) : (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {photos.map((photo) => (
                <PhotoCard
                  key={photo.id}
                  albumId={selectedAlbum.id}
                  photo={photo}
                />
              ))}
            </div>
          )}
        </section>
      ) : loadingAlbums ? (
        <p role="status" className="py-12 text-center text-gray-400">
          Carregando álbuns...
        </p>
      ) : error && albums.length === 0 ? null : albums.length === 0 ? (
        <div className="rounded-2xl border border-gray-800 bg-gray-950 px-6 py-12 text-center">
          <FiImage className="mx-auto mb-3 text-gray-500" size={36} aria-hidden="true" />
          <h2 className="font-semibold text-gray-200">Nenhum álbum criado ainda</h2>
          <p className="mt-2 text-sm text-gray-400">
            Criem um álbum para reunir fotos e conversar sobre cada uma delas.
          </p>
          {!showAlbumForm && (
            <button
              type="button"
              onClick={() => setShowAlbumForm(true)}
              className="mt-5 inline-flex cursor-pointer items-center gap-2 rounded-xl bg-fuchsia-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-fuchsia-500"
            >
              <FiPlus aria-hidden="true" /> Criar primeiro álbum
            </button>
          )}
        </div>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2">
          {albums.map((album) => (
            <AlbumCard key={album.id} album={album} onOpen={openAlbum} />
          ))}
        </div>
      )}
    </div>
  );
}
