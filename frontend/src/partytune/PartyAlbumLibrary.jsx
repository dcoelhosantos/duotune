import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import {
  FiArrowLeft,
  FiCalendar,
  FiCamera,
  FiHeadphones,
  FiImage,
  FiPrinter,
} from "react-icons/fi";
import DuoPageHeading from "../components/DuoPageHeading";
import { getPartyAlbum, listPartyAlbums } from "./partyApi";

function formatDate(value) {
  if (!value) return "Data indisponível";
  return new Date(value).toLocaleDateString("pt-BR", {
    day: "numeric",
    month: "long",
    year: "numeric",
  });
}

function AlbumPhoto({ photo }) {
  const time = new Date(photo.submittedAt).toLocaleTimeString("pt-BR", {
    hour: "2-digit",
    minute: "2-digit",
  });

  return (
    <figure className="party-album-print-photo overflow-hidden rounded-2xl border border-gray-800 bg-gray-950">
      <img
        src={photo.imageData}
        alt={`Foto enviada por ${photo.guestName}`}
        className="party-album-print-image aspect-[4/3] w-full object-cover"
      />
      <figcaption className="party-album-print-caption flex items-center justify-between gap-3 px-4 py-3 text-xs">
        <span className="truncate font-medium text-gray-200">
          {photo.guestName}
        </span>
        <span className="shrink-0 text-gray-500">{time}</span>
      </figcaption>
    </figure>
  );
}

function AlbumCard({ album, onOpen }) {
  return (
    <button
      type="button"
      onClick={() => onOpen(album)}
      className="group cursor-pointer rounded-2xl border border-gray-800 bg-gray-950 p-6 text-left transition hover:border-fuchsia-500/50"
    >
      <div className="flex items-center justify-between gap-3">
        <span className="rounded-full border border-fuchsia-500/30 bg-fuchsia-500/10 px-3 py-1 text-xs font-semibold text-fuchsia-300">
          {album.partyCode}
        </span>
        <span className="inline-flex items-center gap-1 text-xs text-gray-400">
          <FiCalendar size={13} /> {formatDate(album.closedAt)}
        </span>
      </div>
      <div className="mt-5 flex h-36 items-center justify-center rounded-xl border border-gray-800 bg-gradient-to-br from-purple-950/60 via-gray-900 to-gray-950 text-fuchsia-400">
        <div className="text-center">
          <FiImage size={32} className="mx-auto mb-2 opacity-80" />
          <p className="text-xs text-gray-300">
            {album.photoCount} {album.photoCount === 1 ? "foto aprovada" : "fotos aprovadas"}
          </p>
        </div>
      </div>
      <h3 className="mt-4 text-xl font-bold text-white group-hover:text-fuchsia-200">
        {album.title}
      </h3>
      <p className="mt-1 text-xs text-gray-500">
        Álbum privado salvo na conta do DJ
      </p>
    </button>
  );
}

export default function PartyAlbumLibrary() {
  const [albums, setAlbums] = useState([]);
  const [selectedAlbum, setSelectedAlbum] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    const controller = new AbortController();
    listPartyAlbums(controller.signal)
      .then((items) => {
        if (!controller.signal.aborted) setAlbums(items || []);
      })
      .catch((err) => {
        if (!controller.signal.aborted && err.name !== "AbortError") {
          setError(err.message);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });

    return () => controller.abort();
  }, []);

  async function openAlbum(album) {
    setSelectedAlbum({ loading: true, album, photos: [] });
    setError("");
    try {
      setSelectedAlbum(await getPartyAlbum(album.partyId));
    } catch (err) {
      setSelectedAlbum(null);
      setError(err.message || "Não foi possível abrir este álbum.");
    }
  }

  return (
    <div className="party-album-print-root mx-auto max-w-5xl space-y-8 pb-10">
      <style>{`
        @media print {
          @page { margin: 12mm; }
          html, body, #root, #root > *, #root > * > div, main {
            height: auto !important;
            min-height: 0 !important;
            overflow: visible !important;
          }
          main { container-type: normal !important; }
          body * { visibility: hidden !important; }
          .party-album-print-root,
          .party-album-print-root * { visibility: visible !important; }
          .party-album-print-root {
            position: absolute !important;
            top: 0 !important;
            left: 0 !important;
            width: 100% !important;
            max-width: none !important;
            margin: 0 !important;
            padding: 0 !important;
            color: #111 !important;
            background: #fff !important;
          }
          .party-album-print-hide { display: none !important; }
          .party-album-print-grid {
            grid-template-columns: repeat(2, minmax(0, 1fr)) !important;
            gap: 8mm !important;
          }
          .party-album-print-photo {
            break-inside: avoid;
            border: 1px solid #ddd !important;
            color: #111 !important;
            background: #fff !important;
          }
          .party-album-print-image {
            width: 100% !important;
            max-height: 100mm !important;
            aspect-ratio: auto !important;
            object-fit: contain !important;
          }
          .party-album-print-caption, .party-album-print-root h2 {
            color: #111 !important;
          }
        }
      `}</style>
      <header className="party-album-print-hide flex flex-wrap items-end justify-between gap-4">
        <DuoPageHeading
          eyebrow="Histórico de Eventos do DJ"
          title="Álbuns das Festas"
          description="Fotos aprovadas por você nas festas que realizou."
        />
        <Link
          to="/sala"
          className="inline-flex items-center gap-2 rounded-xl bg-fuchsia-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-fuchsia-500"
        >
          <FiHeadphones /> Ir para a Sala da Festa
        </Link>
      </header>

      {error && (
        <p
          role="alert"
          className="party-album-print-hide rounded-xl border border-red-500/30 bg-red-500/10 p-4 text-sm text-red-300"
        >
          {error}
        </p>
      )}

      {selectedAlbum ? (
        <section className="space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <p className="text-xs font-semibold uppercase tracking-wider text-fuchsia-300">
                {selectedAlbum.album.partyCode}
              </p>
              <h2 className="mt-1 text-2xl font-bold text-white">
                {selectedAlbum.album.title}
              </h2>
              <p className="mt-1 flex items-center gap-2 text-sm text-gray-400">
                <FiCalendar /> {formatDate(selectedAlbum.album.closedAt)}
              </p>
            </div>
            <div className="party-album-print-hide flex flex-wrap gap-3">
              <button
                type="button"
                onClick={() => setSelectedAlbum(null)}
                className="inline-flex items-center gap-2 rounded-xl border border-gray-700 px-4 py-2.5 text-sm text-gray-200 hover:bg-gray-800"
              >
                <FiArrowLeft /> Voltar aos álbuns
              </button>
              <button
                type="button"
                onClick={() => window.print()}
                disabled={selectedAlbum.loading || selectedAlbum.photos.length === 0}
                className="inline-flex items-center gap-2 rounded-xl bg-fuchsia-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-fuchsia-500 disabled:cursor-not-allowed disabled:opacity-50"
              >
                <FiPrinter /> Imprimir álbum
              </button>
            </div>
          </div>

          {selectedAlbum.loading ? (
            <p role="status" className="py-12 text-center text-gray-400">
              Carregando fotos...
            </p>
          ) : selectedAlbum.photos.length === 0 ? (
            <div className="rounded-2xl border border-gray-800 bg-gray-950 p-10 text-center">
              <FiImage className="mx-auto mb-3 text-gray-500" size={32} />
              <p className="font-medium text-gray-200">
                Nenhuma foto foi aprovada nesta festa.
              </p>
            </div>
          ) : (
            <div className="party-album-print-grid grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {selectedAlbum.photos.map((photo) => (
                <AlbumPhoto key={photo.id} photo={photo} />
              ))}
            </div>
          )}
        </section>
      ) : loading ? (
        <p role="status" className="py-12 text-center text-gray-400">
          Carregando álbuns...
        </p>
      ) : albums.length === 0 ? (
        <div className="rounded-2xl border border-gray-800 bg-gray-950 p-10 text-center">
          <FiCamera className="mx-auto mb-3 text-gray-500" size={32} />
          <p className="font-medium text-gray-200">
            Suas festas encerradas aparecerão aqui.
          </p>
          <p className="mt-1 text-sm text-gray-500">
            As fotos aprovadas pelo DJ ficam guardadas no álbum de cada festa.
          </p>
        </div>
      ) : (
        <section
          aria-label="Álbuns das festas encerradas"
          className="grid gap-5 md:grid-cols-2"
        >
          {albums.map((album) => (
            <AlbumCard
              key={album.partyId}
              album={album}
              onOpen={(selected) => void openAlbum(selected)}
            />
          ))}
        </section>
      )}
    </div>
  );
}
