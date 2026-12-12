import { useState } from "react";
import { useLocation, Link } from "react-router-dom";
import { useFrameworkInstance } from "../framework/instance";

export default function Login() {
  const { brand, features } = useFrameworkInstance();
  const location = useLocation();
  const [formData, setFormData] = useState({ email: "", password: "" });
  const [error, setError] = useState(null);
  const [isLoading, setIsLoading] = useState(false);

  const validateForm = () => {
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    if (!emailRegex.test(formData.email)) return "Formato de e-mail inválido.";
    if (formData.password.trim() === "") return "A senha é obrigatória.";
    return null;
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    const validationError = validateForm();
    if (validationError) {
      setError(validationError);
      return;
    }
    setError(null);
    setIsLoading(true);

    try {
      const response = await fetch("/api/v1/auth/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(formData),
      });

      const data = await response.json().catch(() => null);

      if (!response.ok) {
        const messages = {
          401: "Credenciais inválidas.",
          403: `O servidor bloqueou o acesso. Verifique o endereço usado para abrir o ${brand.name}.`,
        };
        setError(
          data?.message ||
            messages[response.status] ||
            "O servidor não conseguiu concluir o login. Tente novamente.",
        );
        return;
      }

      if (!data?.accessToken || !data?.user) {
        setError("O servidor retornou uma resposta inválida. Tente novamente.");
        return;
      }

      localStorage.setItem("accessToken", data.accessToken);
      localStorage.setItem("user", JSON.stringify(data.user));
      const destination = location.state?.from;
      const allowDestination =
        destination?.startsWith("/aceitar/") ||
        destination?.startsWith("/grupo");
      window.location.replace(allowDestination ? destination : "/");
      // eslint-disable-next-line no-unused-vars
    } catch (err) {
      setError("Erro de conexão com o servidor.");
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex">
      {/* Coluna da Esquerda (Marca) - Oculta em celulares */}
      <div className="hidden lg:flex lg:w-1/2 bg-purple-950 flex-col justify-center items-center p-12 text-center">
        <h1 className="text-5xl font-bold text-white mb-4">
          {brand.prefix}
          <span className="text-fuchsia-400">{brand.suffix}</span>
        </h1>
        <h2 className="text-3xl font-semibold text-fuchsia-400 mb-6">
          {brand.tagline}
        </h2>
        <p className="text-purple-200 text-lg max-w-md">
          {brand.loginDescription}
        </p>
      </div>

      {/* Coluna da Direita (Formulário) */}
      <div className="w-full lg:w-1/2 bg-gray-950 flex items-center justify-center p-8">
        <div className="max-w-md w-full">
          <h2 className="text-3xl font-bold text-white mb-2">Entrar</h2>
          <p className="text-gray-400 mb-8">{brand.loginSubtitle}</p>

          {location.state?.sessionExpired && !error && (
            <p
              role="status"
              className="mb-6 rounded border border-amber-500/30 bg-amber-500/10 p-3 text-sm text-amber-200"
            >
              Sua sessão do {brand.name} expirou. Entre novamente para
              continuar.
            </p>
          )}

          {error && (
            <div className="bg-red-500/10 border border-red-500 text-red-500 p-3 rounded mb-6 text-sm">
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-5">
            <div>
              <label className="block text-sm text-gray-300 mb-1">
                E-mail do usuário
              </label>
              <input
                type="email"
                placeholder="seu@email.com"
                value={formData.email}
                onChange={(e) =>
                  setFormData({ ...formData, email: e.target.value })
                }
                required
                className="w-full p-3 bg-gray-900 rounded border border-gray-800 focus:border-fuchsia-500 focus:ring-1 focus:ring-fuchsia-500 outline-none text-white transition-colors"
              />
            </div>

            <div>
              <label className="block text-sm text-gray-300 mb-1">Senha</label>
              <input
                type="password"
                placeholder="Digite sua senha"
                value={formData.password}
                onChange={(e) =>
                  setFormData({ ...formData, password: e.target.value })
                }
                required
                className="w-full p-3 bg-gray-900 rounded border border-gray-800 focus:border-fuchsia-500 focus:ring-1 focus:ring-fuchsia-500 outline-none text-white transition-colors"
              />
            </div>

            <button
              type="submit"
              disabled={isLoading}
              className="cursor-pointer w-full p-3 mt-4 bg-fuchsia-600 hover:bg-fuchsia-500 text-white font-semibold rounded transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
            >
              {isLoading ? "Entrando..." : "Entrar"}
            </button>
          </form>

          <p className="text-center text-gray-400 mt-8 text-sm">
            Não tem uma conta?{" "}
            <Link
              to="/cadastrar"
              className="text-fuchsia-400 hover:text-fuchsia-300"
            >
              Criar conta
            </Link>
          </p>

          {features.guestAccess && (
            <div className="mt-6 rounded-xl border border-fuchsia-500/30 bg-fuchsia-500/10 p-4 text-center">
              <p className="text-xs font-semibold uppercase tracking-wider text-fuchsia-300">
                Vai participar como convidado?
              </p>
              <p className="mt-1 text-xs text-gray-300">
                Você não precisa de conta para entrar na festa e pedir músicas.
              </p>
              <Link
                to="/festa/entrar"
                className="mt-3 inline-block w-full rounded-lg border border-fuchsia-400/50 bg-gray-900/80 px-4 py-2.5 text-sm font-semibold text-fuchsia-200 transition hover:bg-fuchsia-600 hover:text-white"
              >
                Entrar com código da festa
              </Link>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
