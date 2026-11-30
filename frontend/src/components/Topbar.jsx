import { useEffect, useRef, useState } from "react";
import { FiChevronDown, FiLogOut, FiSearch, FiUser } from "react-icons/fi";
import { Link, useNavigate } from "react-router-dom";
import { useFrameworkInstance } from "../framework/instance";

export default function Topbar() {
  const [searchTerm, setSearchTerm] = useState("");
  const [isDropdownOpen, setIsDropdownOpen] = useState(false);
  const [showLogoutModal, setShowLogoutModal] = useState(false);
  const dropdownRef = useRef(null);
  const navigate = useNavigate();
  const { features, isPartyTune } = useFrameworkInstance();

  useEffect(() => {
    if (!isDropdownOpen) return;

    const handleOutsideClick = (event) => {
      if (!dropdownRef.current?.contains(event.target)) {
        setIsDropdownOpen(false);
      }
    };

    document.addEventListener("pointerdown", handleOutsideClick);
    return () => document.removeEventListener("pointerdown", handleOutsideClick);
  }, [isDropdownOpen]);

  const handleKeyDown = (e) => {
    if (e.key === "Enter" && searchTerm.trim()) {
      navigate(`/buscar?q=${encodeURIComponent(searchTerm.trim())}`);
    }
  };

  const [storedUser, setStoredUser] = useState(() =>
    JSON.parse(localStorage.getItem("user") || "{}"),
  );

  useEffect(() => {
    const refresh = () =>
      setStoredUser(JSON.parse(localStorage.getItem("user") || "{}"));
    window.addEventListener("profile-updated", refresh);
    return () => window.removeEventListener("profile-updated", refresh);
  }, []);

  const hasDuo = !!storedUser.duoId;
  const userName = storedUser.name
    ? storedUser.name.split(" ")[0]
    : "Meu Perfil";

  const handleLogoutClick = () => {
    setShowLogoutModal(true);
    setIsDropdownOpen(false);
  };

  const confirmLogout = () => {
    localStorage.removeItem("accessToken");
    localStorage.removeItem("user");
    localStorage.removeItem("pendingInvite");
    navigate("/entrar");
  };

  const enterOtherPartyAsGuest = () => {
    setIsDropdownOpen(false);
    localStorage.removeItem("accessToken");
    localStorage.removeItem("user");
    localStorage.removeItem("pendingInvite");
    navigate("/festa/entrar");
  };

  return (
    <>
      <header className="h-20 shrink-0 bg-gray-950 flex items-center justify-between gap-3 px-4 md:px-8 sticky top-0 z-10">
        <div className="relative min-w-0 w-full max-w-96">
          <FiSearch
            className="absolute left-3 top-1/2 -translate-y-1/2 text-gray-400"
            size={20}
          />
          <input
            type="text"
            value={searchTerm}
            onChange={(e) => setSearchTerm(e.target.value)}
            onKeyDown={handleKeyDown}
            placeholder={
              isPartyTune
                ? "Buscar músicas para a festa..."
                : "O que você quer ouvir?"
            }
            className="w-full bg-gray-900 text-white rounded-full py-3 pl-12 pr-4 border border-gray-800 focus:outline-none focus:border-fuchsia-500 focus:ring-1 focus:ring-fuchsia-500 transition-all"
          />
        </div>

        <div className="relative" ref={dropdownRef}>
          <div
            onClick={() => setIsDropdownOpen(!isDropdownOpen)}
            className="flex items-center gap-3 bg-gray-900 rounded-full py-1.5 px-4 cursor-pointer hover:bg-gray-800 transition-colors border border-gray-800"
          >
            <div className="bg-fuchsia-600 rounded-full p-0.5">
              {storedUser.profileImageUrl ? (
                <img
                  src={storedUser.profileImageUrl}
                  alt=""
                  className="w-10 h-10 rounded-full object-cover"
                />
              ) : (
                <FiUser size={18} className="text-white" />
              )}
            </div>
            <span className="hidden sm:inline text-sm font-medium text-white select-none">
              {userName}
            </span>
            <FiChevronDown
              className={`text-gray-400 transition-transform ${isDropdownOpen ? "rotate-180" : ""}`}
            />
          </div>

          {isDropdownOpen && (
            <div className="absolute right-0 mt-1 w-48 bg-gray-900 border border-gray-800 rounded-xl shadow-2xl py-2 z-50 overflow-hidden">
              <Link
                to="/perfil"
                onClick={() => setIsDropdownOpen(false)}
                className="block px-4 py-2 text-sm text-gray-300 hover:bg-gray-800 hover:text-white transition-colors"
              >
                Gerenciar Perfil
              </Link>

              {features.duoManagement ? (
                hasDuo ? (
                  <Link
                    to="/duo"
                    onClick={() => setIsDropdownOpen(false)}
                    className="block px-4 py-2 text-sm text-gray-300 hover:bg-gray-800 hover:text-white transition-colors"
                  >
                    Gerenciar Duo
                  </Link>
                ) : (
                  <>
                    <Link
                      to="/convidar"
                      onClick={() => setIsDropdownOpen(false)}
                      className="block px-4 py-2 text-sm text-gray-300 hover:bg-gray-800 hover:text-white transition-colors"
                    >
                      Enviar Convite
                    </Link>
                    <Link
                      to="/aceitar"
                      onClick={() => setIsDropdownOpen(false)}
                      className="block px-4 py-2 text-sm text-gray-300 hover:bg-gray-800 hover:text-white transition-colors"
                    >
                      Aceitar Convite
                    </Link>
                  </>
                )
              ) : (
                <>
                  <Link
                    to="/sala"
                    onClick={() => setIsDropdownOpen(false)}
                    className="block px-4 py-2 text-sm text-gray-300 hover:bg-gray-800 hover:text-white transition-colors"
                  >
                    Sala da Festa
                  </Link>
                  <button
                    type="button"
                    onClick={enterOtherPartyAsGuest}
                    className="w-full text-left px-4 py-2 text-sm text-gray-300 hover:bg-gray-800 hover:text-white transition-colors cursor-pointer"
                  >
                    Entrar como Convidado
                  </button>
                </>
              )}

              <div className="border-t border-gray-800 my-1"></div>
              <button
                type="button"
                onClick={handleLogoutClick}
                className="w-full text-left px-4 py-2 text-sm text-red-400 hover:bg-gray-800 hover:text-red-300 transition-colors flex items-center gap-2 cursor-pointer"
              >
                <FiLogOut size={16} />
                Sair
              </button>
            </div>
          )}
        </div>
      </header>

      {showLogoutModal && (
        <div
          onClick={() => setShowLogoutModal(false)}
          className="fixed inset-0 bg-black/80 flex items-center justify-center z-50 animate-fade-in px-4"
        >
          <div
            onClick={(e) => e.stopPropagation()}
            className="bg-[#170c30] p-8 rounded-2xl border border-purple-900/50 max-w-sm w-full text-center shadow-2xl"
          >
            <h4 className="text-xl font-bold text-white mb-3">
              Sair da conta?
            </h4>
            <p className="text-gray-400 text-base mb-8">
              Tem certeza que deseja encerrar sua sessão? Você precisará fazer
              login novamente.
            </p>
            <div className="flex gap-4">
              <button
                type="button"
                onClick={() => setShowLogoutModal(false)}
                className="flex-1 py-3 rounded-xl font-medium bg-gray-800 hover:bg-gray-700 text-white transition-colors cursor-pointer text-base"
              >
                Cancelar
              </button>
              <button
                type="button"
                onClick={confirmLogout}
                className="flex-1 py-3 rounded-xl font-medium bg-red-600/90 hover:bg-red-500 text-white transition-colors cursor-pointer shadow-[0_0_15px_-3px_rgba(220,38,38,0.4)] text-base"
              >
                Sim, sair
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}
