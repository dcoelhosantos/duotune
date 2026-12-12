import { useEffect } from "react";
import Profile from "./pages/Profile";
import GuestJoin from "./partytune/GuestJoin";
import MultiTuneGroup from "./multitune/MultiTuneGroup";
import {
  Navigate,
  Route,
  BrowserRouter as Router,
  Routes,
} from "react-router-dom";
import MainLayout from "./components/MainLayout";
import AcceptInvite from "./pages/AcceptInvite.jsx";
import GenerateInvite from "./pages/GenerateInvite.jsx";
import Home from "./pages/Home";
import MusicalMatch from "./pages/MusicalMatch";
import MusicRoom from "./pages/MusicRoom";
import Login from "./pages/Login";
import Register from "./pages/Register";
import Search from "./pages/Search.jsx";
import PlaylistDetails from "./pages/PlaylistDetails";
import { PrivateRoute } from "./routes/PrivateRoute";
import { InviteRoute } from "./routes/InviteRoute";
import { PublicRoute } from "./routes/PublicRoute.jsx";
import Fusion from "./pages/Fusion.jsx";
import ManageDuo from "./duo/ManageDuo.jsx";
import MemoryAlbum from "./pages/MemoryAlbum.jsx";
import Dedications from "./pages/Dedications";
import { useFrameworkInstance } from "./framework/instance";

function App() {
  const { brand, features } = useFrameworkInstance();

  useEffect(() => {
    document.title = brand.name;
  }, [brand.name]);

  return (
    <Router>
      <Routes>
        {features.guestAccess && (
          <Route path="/festa/entrar" element={<GuestJoin />} />
        )}
        {/* Rotas Públicas */}
        <Route element={<PublicRoute />}>
          <Route path="/entrar" element={<Login />} />
          <Route path="/cadastrar" element={<Register />} />
        </Route>

        {/* Rotas Privadas */}
        <Route element={<PrivateRoute />}>
          {/* Telas com o layout padrão do app */}
          <Route element={<MainLayout />}>
            <Route path="/" element={<Home />} />
            <Route path="/sala" element={<MusicRoom />} />
            {features.musicalMatch && (
              <Route path="/match" element={<MusicalMatch />} />
            )}
            <Route path="/buscar" element={<Search />} />
            <Route path="/perfil" element={<Profile />} />
            {features.playlistFusion && (
              <Route path="/fusion" element={<Fusion />} />
            )}
            {features.duoManagement && (
              <Route path="/duo" element={<ManageDuo />} />
            )}
            {features.groupManagement && (
              <Route path="/grupo" element={<MultiTuneGroup />} />
            )}
            {features.memoryAlbum && (
              <Route path="/memorias" element={<MemoryAlbum />} />
            )}
            {features.trackDedication && (
              <Route path="/dedicacoes" element={<Dedications />} />
            )}
            {features.duoManagement && (
              <Route element={<InviteRoute />}>
                <Route path="/convidar" element={<GenerateInvite />} />
                <Route path="/aceitar/:code?" element={<AcceptInvite />} />
              </Route>
            )}
            <Route path="/playlist/:id" element={<PlaylistDetails />} />
          </Route>
        </Route>

        {/* Fallback */}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </Router>
  );
}

export default App;
