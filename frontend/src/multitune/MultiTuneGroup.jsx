import { useEffect, useRef, useState } from "react";
import {
  FiAlertCircle,
  FiCheck,
  FiCheckCircle,
  FiClock,
  FiCopy,
  FiHeadphones,
  FiHeart,
  FiImage,
  FiKey,
  FiLink2,
  FiLogOut,
  FiMusic,
  FiPlusCircle,
  FiRefreshCw,
  FiUsers,
  FiX,
} from "react-icons/fi";
import { Link, useSearchParams } from "react-router-dom";
import DuoPageHeading from "../components/DuoPageHeading";
import {
  createMultiTuneGroup,
  getCurrentMultiTuneGroup,
  joinMultiTuneGroup,
  leaveMultiTuneGroup,
  regenerateMultiTuneInviteCode,
} from "./groupApi";

function formatDateTime(value) {
  if (!value) return "—";
  return new Date(value).toLocaleString("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
  });
}

function formatDate(value) {
  if (!value) return "—";
  return new Date(value).toLocaleDateString("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
  });
}

function ParticipantItem({ participant, isCurrentUser }) {
  const [imageFailed, setImageFailed] = useState(false);
  const initial = (participant.name || "?").trim().charAt(0).toUpperCase();

  return (
    <li className="flex items-center justify-between gap-3 rounded-xl border border-gray-800 bg-gray-900/60 px-4 py-3">
      <div className="flex min-w-0 items-center gap-3">
        <div className="flex h-10 w-10 shrink-0 items-center justify-center overflow-hidden rounded-full border border-fuchsia-500/30 bg-fuchsia-950/60 text-sm font-bold text-fuchsia-200">
          {participant.profileImageUrl && !imageFailed ? (
            <img
              src={participant.profileImageUrl}
              alt=""
              onError={() => setImageFailed(true)}
              className="h-full w-full object-cover"
            />
          ) : (
            initial
          )}
        </div>
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <p className="truncate text-sm font-semibold text-white">
              {participant.name}
            </p>
            {isCurrentUser && (
              <span className="rounded-full border border-fuchsia-400/30 bg-fuchsia-500/15 px-2 py-0.5 text-[11px] font-semibold text-fuchsia-200">
                Você
              </span>
            )}
            {participant.creator && (
              <span className="rounded-full border border-purple-400/30 bg-purple-500/15 px-2 py-0.5 text-[11px] font-medium text-purple-200">
                Criador
              </span>
            )}
          </div>
          <p className="mt-0.5 text-xs text-gray-400">
            Entrou em {formatDateTime(participant.joinedAt)}
          </p>
        </div>
      </div>
    </li>
  );
}

export default function MultiTuneGroup() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [storedUser] = useState(() =>
    JSON.parse(localStorage.getItem("user") || "{}"),
  );

  const [group, setGroup] = useState(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [reloadKey, setReloadKey] = useState(0);

  const [groupName, setGroupName] = useState("");
  const [joinCode, setJoinCode] = useState(() =>
    (searchParams.get("codigo") || "").trim().toUpperCase(),
  );

  const [creating, setCreating] = useState(false);
  const [joining, setJoining] = useState(false);
  const [regenerating, setRegenerating] = useState(false);
  const [leaving, setLeaving] = useState(false);
  const [showLeaveModal, setShowLeaveModal] = useState(false);

  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [copiedType, setCopiedType] = useState(null);
  const copyTimerRef = useRef(null);
  const groupSummaryRef = useRef({ ready: null, participantsCount: null });

  useEffect(() => {
    groupSummaryRef.current = {
      ready: group?.ready ?? null,
      participantsCount: group?.participantsCount ?? null,
    };
  }, [group?.ready, group?.participantsCount]);

  useEffect(() => {
    const controller = new AbortController();
    getCurrentMultiTuneGroup(controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) {
          setGroup(data);
          setError("");
        }
      })
      .catch((err) => {
        if (!controller.signal.aborted && err.name !== "AbortError") {
          setError(err.message);
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setLoading(false);
          setRefreshing(false);
        }
      });

    return () => controller.abort();
  }, [reloadKey]);

  useEffect(() => {
    if (!group?.id) return undefined;
    let active = true;
    let controller = null;

    async function pollGroup() {
      if (document.visibilityState === "hidden") return;
      controller?.abort();
      controller = new AbortController();
      try {
        const latest = await getCurrentMultiTuneGroup(controller.signal);
        if (!active || controller.signal.aborted) return;
        const previous = groupSummaryRef.current;
        const changed =
          previous.ready !== (latest?.ready ?? null) ||
          previous.participantsCount !== (latest?.participantsCount ?? null);
        setGroup(latest);
        if (changed) {
          window.dispatchEvent(new Event("multitune-group-updated"));
        }
      } catch {
        // Ignora falha transitória no polling silencioso.
      }
    }

    const timer = setInterval(() => {
      void pollGroup();
    }, 5000);
    const onVisibility = () => {
      if (document.visibilityState === "visible") {
        void pollGroup();
      }
    };
    document.addEventListener("visibilitychange", onVisibility);

    return () => {
      active = false;
      clearInterval(timer);
      document.removeEventListener("visibilitychange", onVisibility);
      controller?.abort();
    };
  }, [group?.id]);

  useEffect(() => {
    return () => {
      if (copyTimerRef.current) clearTimeout(copyTimerRef.current);
    };
  }, []);

  useEffect(() => {
    if (!showLeaveModal) return undefined;
    const onKeyDown = (event) => {
      if (event.key === "Escape" && !leaving) {
        setShowLeaveModal(false);
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [showLeaveModal, leaving]);

  function handleRefresh() {
    if (refreshing) return;
    setRefreshing(true);
    setError("");
    setNotice("");
    setReloadKey((value) => value + 1);
  }

  async function handleCopy(text, type) {
    if (!text) return;
    try {
      await navigator.clipboard.writeText(text);
      setCopiedType(type);
      if (copyTimerRef.current) clearTimeout(copyTimerRef.current);
      copyTimerRef.current = setTimeout(() => setCopiedType(null), 2500);
    } catch {
      setError(
        "Não foi possível copiar automaticamente. Selecione e copie o código manualmente.",
      );
    }
  }

  async function handleCreateGroup(event) {
    event.preventDefault();
    const trimmed = groupName.trim();
    if (trimmed.length < 2 || trimmed.length > 100) {
      setError("O nome do grupo deve ter entre 2 e 100 caracteres.");
      return;
    }
    if (creating || joining) return;

    setCreating(true);
    setError("");
    setNotice("");
    try {
      const created = await createMultiTuneGroup(trimmed);
      setGroup(created);
      setGroupName("");
      setJoinCode("");
      if (searchParams.has("codigo")) {
        setSearchParams({}, { replace: true });
      }
      setNotice(
        `Grupo "${created.name}" criado! Compartilhe o código ${created.inviteCode} com mais 2 amigos para ativá-lo.`,
      );
    } catch (err) {
      setError(err.message);
    } finally {
      setCreating(false);
    }
  }

  async function handleJoinGroup(event) {
    event.preventDefault();
    const normalized = joinCode.trim().toUpperCase();
    if (!normalized) {
      setError("Informe o código de convite do grupo.");
      return;
    }
    if (joining || creating) return;

    setJoining(true);
    setError("");
    setNotice("");
    try {
      const joined = await joinMultiTuneGroup(normalized);
      setGroup(joined);
      setJoinCode("");
      if (searchParams.has("codigo")) {
        setSearchParams({}, { replace: true });
      }
      setNotice(
        joined.ready
          ? `Você entrou no grupo "${joined.name}"! O grupo está ativo e pronto para uso.`
          : `Você entrou no grupo "${joined.name}"! Falta apenas ${joined.minParticipants - joined.participantsCount} participante(s) para ativá-lo.`,
      );
    } catch (err) {
      setError(err.message);
    } finally {
      setJoining(false);
    }
  }

  async function handleRegenerateCode() {
    if (!group || regenerating) return;
    setRegenerating(true);
    setError("");
    setNotice("");
    try {
      const updated = await regenerateMultiTuneInviteCode();
      setGroup((prev) =>
        prev
          ? {
              ...prev,
              inviteCode: updated.inviteCode,
              inviteExpiresAt: updated.inviteExpiresAt,
              inviteExpired: false,
            }
          : prev,
      );
      setNotice(
        `Novo código gerado: ${updated.inviteCode} (válido por 24 horas).`,
      );
    } catch (err) {
      setError(err.message);
    } finally {
      setRegenerating(false);
    }
  }

  async function handleConfirmLeave() {
    if (leaving) return;
    setLeaving(true);
    setError("");
    setNotice("");
    try {
      const previousName = group?.name;
      await leaveMultiTuneGroup();
      setShowLeaveModal(false);
      setGroup(null);
      setNotice(
        previousName
          ? `Você saiu do grupo "${previousName}". Agora você pode criar um novo grupo ou entrar em outro com código.`
          : "Você saiu do grupo.",
      );
    } catch (err) {
      setError(err.message);
      setShowLeaveModal(false);
    } finally {
      setLeaving(false);
    }
  }

  const missingToActivate = group
    ? Math.max(0, group.minParticipants - group.participantsCount)
    : 0;
  const isFull = group ? group.participantsCount >= group.maxParticipants : false;
  const freeSlots = group
    ? Math.max(0, group.maxParticipants - group.participantsCount)
    : 0;
  const inviteLink = group
    ? `${window.location.origin}/grupo?codigo=${encodeURIComponent(group.inviteCode)}`
    : "";

  return (
    <div className="mx-auto max-w-5xl space-y-8 pb-10">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <DuoPageHeading
          eyebrow="Grupo MultiTune · 3 a 10 participantes"
          title="Meu Grupo"
          description="Crie um grupo com código de convite válido por 24 horas ou entre no grupo dos seus amigos para desbloquear a sala musical, o match coletivo, as playlists públicas e os álbuns de memórias."
        />
        {group && (
          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              onClick={handleRefresh}
              disabled={refreshing}
              className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-gray-700 bg-gray-900 px-4 py-2.5 text-sm font-medium text-gray-200 transition hover:border-gray-500 hover:text-white disabled:cursor-wait disabled:opacity-50"
            >
              <FiRefreshCw
                size={16}
                className={refreshing ? "animate-spin" : ""}
                aria-hidden="true"
              />
              {refreshing ? "Atualizando..." : "Atualizar"}
            </button>
            <button
              type="button"
              onClick={() => setShowLeaveModal(true)}
              className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-red-500/30 bg-red-500/10 px-4 py-2.5 text-sm font-semibold text-red-300 transition hover:border-red-400/50 hover:bg-red-500/20"
            >
              <FiLogOut size={16} aria-hidden="true" /> Sair do grupo
            </button>
          </div>
        )}
      </header>

      {error && (
        <div
          role="alert"
          className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-red-500/30 bg-red-500/10 px-4 py-3 text-sm text-red-200"
        >
          <span className="flex items-center gap-2">
            <FiAlertCircle className="shrink-0 text-red-400" size={18} />
            {error}
          </span>
          <button
            type="button"
            onClick={() => setError("")}
            aria-label="Fechar aviso de erro"
            className="cursor-pointer rounded-lg p-1 text-red-300 hover:bg-red-500/20"
          >
            <FiX size={16} />
          </button>
        </div>
      )}

      {notice && (
        <div
          role="status"
          className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-emerald-500/30 bg-emerald-500/10 px-4 py-3 text-sm text-emerald-200"
        >
          <span className="flex items-center gap-2">
            <FiCheckCircle className="shrink-0 text-emerald-400" size={18} />
            {notice}
          </span>
          <button
            type="button"
            onClick={() => setNotice("")}
            aria-label="Fechar aviso"
            className="cursor-pointer rounded-lg p-1 text-emerald-300 hover:bg-emerald-500/20"
          >
            <FiX size={16} />
          </button>
        </div>
      )}

      {loading ? (
        <p role="status" className="py-12 text-center text-gray-400">
          Carregando informações do seu grupo...
        </p>
      ) : !group ? (
        <>
          <div className="grid gap-6 md:grid-cols-2">
            <section className="rounded-2xl border border-gray-800 bg-gray-950/80 p-6 flex flex-col justify-between space-y-5">
              <div className="space-y-3">
                <div className="inline-flex h-11 w-11 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
                  <FiPlusCircle size={22} aria-hidden="true" />
                </div>
                <div>
                  <h2 className="text-lg font-semibold text-white">
                    Criar um grupo MultiTune
                  </h2>
                  <p className="mt-1.5 text-sm leading-relaxed text-gray-400">
                    Escolha o nome do grupo e receba um código de convite válido
                    por 24 horas para chamar de 2 a 9 amigos.
                  </p>
                </div>
              </div>

              <form onSubmit={handleCreateGroup} className="space-y-4">
                <div>
                  <label
                    htmlFor="multitune-group-name"
                    className="mb-1.5 block text-sm font-medium text-gray-200"
                  >
                    Nome do grupo
                  </label>
                  <input
                    id="multitune-group-name"
                    type="text"
                    value={groupName}
                    onChange={(event) => setGroupName(event.target.value)}
                    minLength={2}
                    maxLength={100}
                    required
                    placeholder="Ex.: Galera da Faculdade"
                    className="w-full rounded-xl border border-gray-700 bg-gray-900 px-4 py-3 text-sm text-white placeholder:text-gray-500 focus:border-fuchsia-500 focus:outline-none focus:ring-1 focus:ring-fuchsia-500"
                  />
                  <p className="mt-1.5 text-right text-xs text-gray-500">
                    {groupName.trim().length}/100 caracteres
                  </p>
                </div>

                <button
                  type="submit"
                  disabled={groupName.trim().length < 2 || creating || joining}
                  className="inline-flex w-full cursor-pointer items-center justify-center gap-2 rounded-xl bg-fuchsia-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-fuchsia-500 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  <FiPlusCircle size={18} aria-hidden="true" />
                  {creating ? "Criando grupo..." : "Criar grupo"}
                </button>
              </form>
            </section>

            <section className="rounded-2xl border border-gray-800 bg-gray-950/80 p-6 flex flex-col justify-between space-y-5">
              <div className="space-y-3">
                <div className="inline-flex h-11 w-11 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
                  <FiKey size={22} aria-hidden="true" />
                </div>
                <div>
                  <h2 className="text-lg font-semibold text-white">
                    Entrar com código de convite
                  </h2>
                  <p className="mt-1.5 text-sm leading-relaxed text-gray-400">
                    Recebeu um código como{" "}
                    <span className="font-mono text-fuchsia-300">MLT-XXXXX</span>
                    ? Informe abaixo para entrar no grupo imediatamente.
                  </p>
                </div>
              </div>

              <form onSubmit={handleJoinGroup} className="space-y-4">
                <div>
                  <label
                    htmlFor="multitune-invite-code"
                    className="mb-1.5 block text-sm font-medium text-gray-200"
                  >
                    Código de convite
                  </label>
                  <input
                    id="multitune-invite-code"
                    type="text"
                    value={joinCode}
                    onChange={(event) =>
                      setJoinCode(event.target.value.toUpperCase())
                    }
                    maxLength={64}
                    required
                    placeholder="Ex.: MLT-A9K2P"
                    className="w-full rounded-xl border border-gray-700 bg-gray-900 px-4 py-3 font-mono text-sm uppercase tracking-wider text-white placeholder:font-sans placeholder:normal-case placeholder:tracking-normal placeholder:text-gray-500 focus:border-fuchsia-500 focus:outline-none focus:ring-1 focus:ring-fuchsia-500"
                  />
                  <p className="mt-1.5 text-xs text-gray-500">
                    Cada conta participa de um grupo MultiTune por vez.
                  </p>
                </div>

                <button
                  type="submit"
                  disabled={!joinCode.trim() || joining || creating}
                  className="inline-flex w-full cursor-pointer items-center justify-center gap-2 rounded-xl border border-fuchsia-500/50 bg-fuchsia-500/15 px-5 py-3 text-sm font-semibold text-fuchsia-100 transition hover:bg-fuchsia-600 hover:text-white disabled:cursor-not-allowed disabled:opacity-50"
                >
                  <FiKey size={18} aria-hidden="true" />
                  {joining ? "Entrando no grupo..." : "Entrar no grupo"}
                </button>
              </form>
            </section>
          </div>

          <section className="rounded-2xl border border-gray-800 bg-gray-950/60 p-5">
            <h3 className="text-xs font-semibold uppercase tracking-widest text-fuchsia-300">
              Como funcionam os grupos MultiTune
            </h3>
            <div className="mt-3 grid gap-4 text-xs leading-relaxed text-gray-400 sm:grid-cols-3">
              <p>
                <strong className="text-gray-200">3 a 10 participantes:</strong>{" "}
                o grupo começa em formação e fica ativo assim que o 3º amigo
                entrar.
              </p>
              <p>
                <strong className="text-gray-200">Código válido por 24h:</strong>{" "}
                qualquer participante pode copiar ou renovar o código de convite
                sempre que quiser chamar mais pessoas.
              </p>
              <p>
                <strong className="text-gray-200">
                  Entrada e saída livres:
                </strong>{" "}
                você pode sair do grupo quando quiser e entrar em outro com um
                novo código.
              </p>
            </div>
          </section>
        </>
      ) : (
        <>
          <section className="rounded-3xl border border-fuchsia-500/30 bg-gradient-to-br from-purple-950/80 via-gray-950 to-gray-950 p-6 sm:p-8 shadow-xl space-y-6">
            <div className="flex flex-wrap items-start justify-between gap-4">
              <div>
                <div className="flex flex-wrap items-center gap-2">
                  {group.ready ? (
                    <span className="inline-flex items-center gap-2 rounded-full border border-emerald-400/30 bg-emerald-500/15 px-3 py-1 text-xs font-semibold text-emerald-200">
                      <span className="h-2 w-2 rounded-full bg-emerald-400" />
                      Grupo ativo · {group.participantsCount}/
                      {group.maxParticipants} integrantes
                    </span>
                  ) : (
                    <span className="inline-flex items-center gap-2 rounded-full border border-amber-400/30 bg-amber-500/15 px-3 py-1 text-xs font-semibold text-amber-200">
                      <span className="h-2 w-2 rounded-full bg-amber-400 animate-pulse" />
                      Em formação · {group.participantsCount}/
                      {group.minParticipants} mínimos
                    </span>
                  )}
                  <span className="text-xs text-gray-400">
                    Criado em {formatDate(group.createdAt)}
                  </span>
                </div>
                <h2 className="mt-3 text-2xl sm:text-3xl font-bold text-white">
                  {group.name}
                </h2>
                <p className="mt-2 text-sm text-gray-300 max-w-2xl">
                  {group.ready
                    ? "Seu grupo está completo para curtir a sala musical coletiva com votação, o match do grupo, as playlists públicas e os álbuns de memórias."
                    : `Convide mais ${missingToActivate} ${missingToActivate === 1 ? "participante" : "participantes"} para ativar o grupo (mínimo de ${group.minParticipants} e máximo de ${group.maxParticipants} integrantes).`}
                </p>
              </div>
            </div>

            {!group.ready && (
              <div className="space-y-2 rounded-2xl border border-amber-500/20 bg-amber-500/5 p-4">
                <div className="flex items-center justify-between text-xs">
                  <span className="font-medium text-amber-200">
                    Progresso para ativação do grupo
                  </span>
                  <span className="font-semibold text-amber-100">
                    {group.participantsCount} de {group.minParticipants}{" "}
                    participantes
                  </span>
                </div>
                <div className="h-2 w-full overflow-hidden rounded-full bg-gray-800">
                  <div
                    className="h-full rounded-full bg-gradient-to-r from-amber-400 to-fuchsia-500 transition-all"
                    style={{
                      width: `${Math.min(100, Math.round((group.participantsCount / group.minParticipants) * 100))}%`,
                    }}
                  />
                </div>
              </div>
            )}

            <div className="rounded-2xl border border-gray-800 bg-gray-900/70 p-5 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-4">
                <div>
                  <p className="text-xs font-semibold uppercase tracking-wider text-fuchsia-300">
                    Código de convite do grupo
                  </p>
                  <div className="mt-2 flex flex-wrap items-center gap-3">
                    <span className="rounded-xl border border-fuchsia-500/30 bg-gray-950 px-4 py-2 font-mono text-xl font-bold tracking-widest text-white">
                      {group.inviteCode}
                    </span>
                    {group.inviteExpired ? (
                      <span className="inline-flex items-center gap-1.5 rounded-full border border-red-500/30 bg-red-500/15 px-3 py-1 text-xs font-semibold text-red-200">
                        <FiClock size={13} aria-hidden="true" /> Expirado
                      </span>
                    ) : (
                      <span className="inline-flex items-center gap-1.5 text-xs text-gray-400">
                        <FiClock size={13} aria-hidden="true" /> Válido até{" "}
                        {formatDateTime(group.inviteExpiresAt)}
                      </span>
                    )}
                  </div>
                </div>

                <div className="flex flex-wrap items-center gap-2">
                  <button
                    type="button"
                    disabled={group.inviteExpired || isFull}
                    onClick={() => handleCopy(group.inviteCode, "code")}
                    className="inline-flex cursor-pointer items-center gap-2 rounded-xl bg-fuchsia-600 px-4 py-2.5 text-xs font-semibold text-white transition hover:bg-fuchsia-500 disabled:cursor-not-allowed disabled:opacity-40"
                  >
                    {copiedType === "code" ? (
                      <>
                        <FiCheck size={15} aria-hidden="true" /> Código copiado!
                      </>
                    ) : (
                      <>
                        <FiCopy size={15} aria-hidden="true" /> Copiar código
                      </>
                    )}
                  </button>

                  <button
                    type="button"
                    disabled={group.inviteExpired || isFull}
                    onClick={() => handleCopy(inviteLink, "link")}
                    className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-gray-700 bg-gray-950 px-4 py-2.5 text-xs font-semibold text-gray-200 transition hover:border-fuchsia-400/50 hover:text-white disabled:cursor-not-allowed disabled:opacity-40"
                  >
                    {copiedType === "link" ? (
                      <>
                        <FiCheck size={15} aria-hidden="true" /> Link copiado!
                      </>
                    ) : (
                      <>
                        <FiLink2 size={15} aria-hidden="true" /> Copiar link
                      </>
                    )}
                  </button>

                  <button
                    type="button"
                    disabled={regenerating || isFull}
                    onClick={handleRegenerateCode}
                    className="inline-flex cursor-pointer items-center gap-2 rounded-xl border border-fuchsia-500/30 bg-fuchsia-500/10 px-4 py-2.5 text-xs font-semibold text-fuchsia-200 transition hover:bg-fuchsia-500/20 disabled:cursor-not-allowed disabled:opacity-40"
                  >
                    <FiRefreshCw
                      size={14}
                      className={regenerating ? "animate-spin" : ""}
                      aria-hidden="true"
                    />
                    {regenerating ? "Gerando..." : "Gerar novo código"}
                  </button>
                </div>
              </div>

              {isFull && (
                <p className="text-xs text-amber-200">
                  Este grupo atingiu o limite máximo de {group.maxParticipants}{" "}
                  participantes. Novos convites ficam disponíveis se alguma vaga
                  for liberada.
                </p>
              )}
              {!isFull && group.inviteExpired && (
                <p className="text-xs text-amber-200">
                  O código atual expirou após 24 horas. Clique em{" "}
                  <strong>Gerar novo código</strong> para convidar mais
                  participantes.
                </p>
              )}
            </div>
          </section>

          <section className="rounded-2xl border border-gray-800 bg-gray-950/70 p-6 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-3">
                <div className="inline-flex h-10 w-10 items-center justify-center rounded-xl bg-fuchsia-500/15 text-fuchsia-400">
                  <FiUsers size={20} aria-hidden="true" />
                </div>
                <div>
                  <h3 className="text-base font-semibold text-white">
                    Participantes ({group.participantsCount}/
                    {group.maxParticipants})
                  </h3>
                  <p className="text-xs text-gray-400">
                    {freeSlots === 0
                      ? "Todas as vagas do grupo estão preenchidas."
                      : `${freeSlots} ${freeSlots === 1 ? "vaga disponível" : "vagas disponíveis"} para novos amigos.`}
                  </p>
                </div>
              </div>
            </div>

            <ul className="grid gap-3 sm:grid-cols-2">
              {group.participants.map((participant) => (
                <ParticipantItem
                  key={participant.userId}
                  participant={participant}
                  isCurrentUser={participant.userId === storedUser.id}
                />
              ))}
            </ul>
          </section>
        </>
      )}

      <section aria-labelledby="multitune-group-shortcuts" className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2
            id="multitune-group-shortcuts"
            className="text-sm font-semibold uppercase tracking-widest text-gray-400"
          >
            Experiências do MultiTune
          </h2>
          {group && (
            <span
              className={`text-xs font-medium ${group.ready ? "text-emerald-300" : "text-amber-300"}`}
            >
              {group.ready
                ? "Todas liberadas para o seu grupo"
                : `Liberam ao atingir ${group.minParticipants} participantes`}
            </span>
          )}
        </div>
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

      {showLeaveModal && group && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="leave-group-modal-title"
          onClick={() => !leaving && setShowLeaveModal(false)}
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 px-4"
        >
          <div
            onClick={(event) => event.stopPropagation()}
            className="w-full max-w-md rounded-2xl border border-purple-900/50 bg-[#170c30] p-7 shadow-2xl space-y-5"
          >
            <div>
              <h3
                id="leave-group-modal-title"
                className="text-xl font-bold text-white"
              >
                Sair do grupo &ldquo;{group.name}&rdquo;?
              </h3>
              <p className="mt-2.5 text-sm leading-relaxed text-gray-300">
                {group.participantsCount <= 1
                  ? "Você é o único integrante no momento. Ao sair, este grupo será encerrado e você ficará livre para criar ou entrar em outro."
                  : group.ready &&
                      group.participantsCount === group.minParticipants
                    ? `Com a sua saída, o grupo ficará com ${group.participantsCount - 1} integrantes e voltará para Em formação até atingir ${group.minParticipants} participantes novamente.`
                    : "Você perderá acesso imediato à sala, às playlists públicas e aos álbuns deste grupo, mas poderá voltar usando um código válido ou participar de outro grupo."}
              </p>
            </div>
            <div className="flex gap-3">
              <button
                type="button"
                disabled={leaving}
                onClick={() => setShowLeaveModal(false)}
                className="flex-1 cursor-pointer rounded-xl bg-gray-800 py-3 text-sm font-semibold text-white transition hover:bg-gray-700 disabled:opacity-50"
              >
                Cancelar
              </button>
              <button
                type="button"
                disabled={leaving}
                onClick={handleConfirmLeave}
                className="flex-1 cursor-pointer rounded-xl bg-red-600 py-3 text-sm font-semibold text-white transition hover:bg-red-500 disabled:cursor-wait disabled:opacity-50"
              >
                {leaving ? "Saindo..." : "Sim, sair"}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
