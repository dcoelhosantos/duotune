import {
  FiHeadphones,
  FiHeart,
  FiImage,
  FiKey,
  FiMusic,
  FiPlusCircle,
  FiUsers,
} from "react-icons/fi";
import { Link } from "react-router-dom";
import DuoPageHeading from "../components/DuoPageHeading";

export default function MultiTuneGroup() {
  return (
    <div className="mx-auto max-w-5xl space-y-8 pb-10">
      <DuoPageHeading
        eyebrow="Grupo MultiTune · 3 a 10 participantes"
        title="Meu Grupo"
        description="Forme ou associe-se a um grupo de 3 a 10 integrantes com código de convite válido por 24 horas para liberar a sala musical, o match coletivo, as playlists públicas e os álbuns de memórias."
      />

      <div className="grid gap-5 md:grid-cols-2">
        <section className="rounded-2xl border border-gray-800 bg-gray-950/70 p-6 space-y-4">
          <div className="inline-flex h-11 w-11 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
            <FiPlusCircle size={22} aria-hidden="true" />
          </div>
          <div>
            <h2 className="text-lg font-semibold text-white">
              Criar um grupo MultiTune
            </h2>
            <p className="mt-1.5 text-sm leading-relaxed text-gray-400">
              Defina o nome do grupo e gere um código de convite (válido por
              24h) para chamar de 2 a 9 amigos. O grupo fica ativo assim que
              atingir 3 integrantes.
            </p>
          </div>
          <div className="rounded-xl border border-dashed border-fuchsia-500/30 bg-fuchsia-500/5 px-4 py-3 text-xs text-fuchsia-200/90">
            Espaço reservado para criação de grupo e geração de código de
            convite (fluxo completo na Issue #120).
          </div>
        </section>

        <section className="rounded-2xl border border-gray-800 bg-gray-950/70 p-6 space-y-4">
          <div className="inline-flex h-11 w-11 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
            <FiKey size={22} aria-hidden="true" />
          </div>
          <div>
            <h2 className="text-lg font-semibold text-white">
              Entrar com código de convite
            </h2>
            <p className="mt-1.5 text-sm leading-relaxed text-gray-400">
              Recebeu um código de convite de um amigo? Informe o código para se
              associar ao grupo imediatamente (cada conta participa de um grupo
              ativo por vez).
            </p>
          </div>
          <div className="rounded-xl border border-dashed border-fuchsia-500/30 bg-fuchsia-500/5 px-4 py-3 text-xs text-fuchsia-200/90">
            Espaço reservado para entrada por código de convite (fluxo completo
            na Issue #120).
          </div>
        </section>
      </div>

      <section className="rounded-2xl border border-gray-800 bg-gray-950/70 p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <div className="inline-flex h-10 w-10 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
              <FiUsers size={20} aria-hidden="true" />
            </div>
            <div>
              <h2 className="text-base font-semibold text-white">
                Participantes e status do grupo
              </h2>
              <p className="text-xs text-gray-400">
                Acompanhe quem está no grupo, renove o código de convite quando
                expirar ou saia voluntariamente quando quiser.
              </p>
            </div>
          </div>
          <span className="rounded-full border border-fuchsia-500/30 bg-fuchsia-500/10 px-3 py-1 text-xs font-semibold text-fuchsia-300">
            3 a 10 integrantes
          </span>
        </div>
        <div className="rounded-xl border border-dashed border-gray-700 bg-gray-900/50 px-4 py-4 text-xs text-gray-400">
          A lista de participantes associados, o status do grupo (Em formação /
          Ativo) e a renovação de convite serão exibidos aqui na Issue #120.
        </div>
      </section>

      <section aria-labelledby="multitune-group-shortcuts" className="space-y-4">
        <h2
          id="multitune-group-shortcuts"
          className="text-sm font-semibold uppercase tracking-widest text-gray-400"
        >
          Experiências do MultiTune
        </h2>
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <Link
            to="/sala"
            className="group rounded-2xl border border-gray-800 bg-gray-950/70 p-4 transition hover:border-fuchsia-500/40 hover:bg-gray-900"
          >
            <FiHeadphones
              size={20}
              className="mb-3 text-fuchsia-400"
              aria-hidden="true"
            />
            <h3 className="text-sm font-semibold text-white group-hover:text-fuchsia-300 transition-colors">
              Sala Musical
            </h3>
            <p className="mt-1 text-xs text-gray-400">
              Reprodução coletiva e votação de faixas na fila.
            </p>
          </Link>

          <Link
            to="/match"
            className="group rounded-2xl border border-gray-800 bg-gray-950/70 p-4 transition hover:border-fuchsia-500/40 hover:bg-gray-900"
          >
            <FiHeart
              size={20}
              className="mb-3 text-fuchsia-400"
              aria-hidden="true"
            />
            <h3 className="text-sm font-semibold text-white group-hover:text-fuchsia-300 transition-colors">
              Match do Grupo
            </h3>
            <p className="mt-1 text-xs text-gray-400">
              Afinidade musical coletiva entre todos os integrantes.
            </p>
          </Link>

          <Link
            to="/"
            className="group rounded-2xl border border-gray-800 bg-gray-950/70 p-4 transition hover:border-fuchsia-500/40 hover:bg-gray-900"
          >
            <FiMusic
              size={20}
              className="mb-3 text-fuchsia-400"
              aria-hidden="true"
            />
            <h3 className="text-sm font-semibold text-white group-hover:text-fuchsia-300 transition-colors">
              Playlists
            </h3>
            <p className="mt-1 text-xs text-gray-400">
              Biblioteca com playlists públicas do grupo e privadas.
            </p>
          </Link>

          <Link
            to="/memorias"
            className="group rounded-2xl border border-gray-800 bg-gray-950/70 p-4 transition hover:border-fuchsia-500/40 hover:bg-gray-900"
          >
            <FiImage
              size={20}
              className="mb-3 text-fuchsia-400"
              aria-hidden="true"
            />
            <h3 className="text-sm font-semibold text-white group-hover:text-fuchsia-300 transition-colors">
              Álbuns de Memórias
            </h3>
            <p className="mt-1 text-xs text-gray-400">
              Múltiplos álbuns de fotos com conversa em cada registro.
            </p>
          </Link>
        </div>
      </section>
    </div>
  );
}
