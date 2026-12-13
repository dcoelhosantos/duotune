import { FiCheckCircle, FiThumbsUp, FiUsers } from "react-icons/fi";

export default function MultiTuneVotingPanel({ active, onlineCount }) {
  const requiredVotes = Math.max(2, Math.floor(onlineCount / 2) + 1);

  return (
    <section
      aria-label="Votação da fila do grupo"
      className="rounded-2xl border border-gray-800 bg-gray-950/60 p-5"
    >
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2">
          <FiThumbsUp className="text-fuchsia-400" aria-hidden="true" />
          <h2 className="text-sm font-semibold text-white">Votação da fila</h2>
        </div>
        <div className="flex flex-wrap items-center gap-2 text-xs">
          <span className="inline-flex items-center gap-1.5 rounded-full border border-gray-800 bg-gray-900 px-3 py-1 text-gray-300">
            <FiUsers size={12} className="text-fuchsia-400" />
            {onlineCount === 1
              ? "1 online na sala"
              : `${onlineCount} online na sala`}
          </span>
          <span className="inline-flex items-center gap-1.5 rounded-full border border-fuchsia-500/30 bg-fuchsia-500/10 px-3 py-1 font-medium text-fuchsia-200">
            <FiCheckCircle size={12} />
            Quórum atual: {requiredVotes} votos
          </span>
        </div>
      </div>

      <p className="mt-3 text-xs leading-relaxed text-gray-400">
        {active
          ? `As músicas sugeridas entram na fila ao atingir maioria simples dos participantes online (mínimo de 2 votos — hoje ${requiredVotes} votos para aprovar).`
          : "Entre na sala musical para sugerir faixas e votar nas próximas músicas da fila."}
      </p>

      <div className="mt-4 rounded-xl border border-dashed border-fuchsia-500/30 bg-fuchsia-500/5 px-4 py-3 text-xs text-fuchsia-200/90">
        Área integrada à sala para sugestões e votação da fila (controles
        interativos de envio e voto serão concluídos na Issue #122).
      </div>
    </section>
  );
}
