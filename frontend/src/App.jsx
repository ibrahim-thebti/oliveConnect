// Application web : Portail public + six espaces (composant « Application web », étape 3.2).
import { Link, Navigate, Route, Routes } from 'react-router-dom';
import Connexion from './ecrans/Connexion.jsx';
import Espace, { ESPACES } from './ecrans/Espace.jsx';
import Accueil from './ecrans/public/Accueil.jsx';
import CarteVergers from './ecrans/public/CarteVergers.jsx';
import Inscription from './ecrans/public/Inscription.jsx';
import { ESPACE_PAR_PROFIL, useSession } from './services/session.jsx';

function EnTete() {
  const { compte, seDeconnecter } = useSession();
  return (
    <header className="entete">
      <Link to={compte ? ESPACE_PAR_PROFIL[compte.profil] ?? '/' : '/'} className="marque">OliveConnect</Link>
      {compte ? (
        <span className="compte">
          {compte.prenom} {compte.nom}
          <button type="button" className="secondaire" onClick={seDeconnecter}>Se déconnecter</button>
        </span>
      ) : (
        <span className="compte"><Link to="/carte">Carte</Link><Link to="/connexion">Se connecter</Link></span>
      )}
    </header>
  );
}

/** ENF5 côté client : espace réservé à ses profils (le serveur contrôle aussi chaque requête). */
function Protege({ profils, children }) {
  const { compte, chargement } = useSession();
  if (chargement) return <p className="carte">Chargement…</p>;
  if (!compte) return <Navigate to="/connexion" replace />;
  if (!profils.includes(compte.profil)) return <Navigate to={ESPACE_PAR_PROFIL[compte.profil] ?? '/'} replace />;
  return children;
}

export default function App() {
  return (
    <>
      <EnTete />
      <Routes>
        <Route path="/" element={<Accueil />} />
        <Route path="/carte" element={<CarteVergers />} />
        <Route path="/connexion" element={<Connexion />} />
        <Route path="/inscription" element={<Inscription />} />
        {Object.entries(ESPACES).map(([cle, e]) => (
          <Route key={cle} path={`/${cle}/*`}
                 element={<Protege profils={e.profils}><Espace cle={cle} /></Protege>} />
        ))}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </>
  );
}
