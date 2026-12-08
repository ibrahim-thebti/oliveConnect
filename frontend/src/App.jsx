// Application web : Portail public + six espaces (composant « Application web », étape 3.2).
import { useEffect, useState } from 'react';
import { Link, NavLink, Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { Squelette } from './composants/commun.jsx';
import Icone, { Logo } from './composants/icones.jsx';
import Connexion from './ecrans/Connexion.jsx';
import Espace, { ESPACES } from './ecrans/Espace.jsx';
import Accueil from './ecrans/public/Accueil.jsx';
import CarteVergers from './ecrans/public/CarteVergers.jsx';
import Inscription from './ecrans/public/Inscription.jsx';
import { ESPACE_PAR_PROFIL, useSession } from './services/session.jsx';

function EnTete() {
  const { compte, seDeconnecter } = useSession();
  const { pathname } = useLocation();
  const [ouvert, setOuvert] = useState(false);
  useEffect(() => { setOuvert(false); }, [pathname]);
  return (
    <header className="site-entete">
      <div className="site-entete-interieur">
        <Link to="/" className="site-marque" aria-label="OliveConnect, accueil"><Logo taille={34} /></Link>
        <button type="button" className="bouton-icone site-menu-bouton" aria-label={ouvert ? 'Fermer le menu' : 'Ouvrir le menu'}
                aria-expanded={ouvert} aria-controls="site-nav" onClick={() => setOuvert(!ouvert)}>
          <Icone nom={ouvert ? 'fermer' : 'menu'} />
        </button>
        <nav id="site-nav" className={`site-nav${ouvert ? ' ouvert' : ''}`} aria-label="Navigation du site">
          <NavLink to="/" end>Accueil</NavLink>
          <NavLink to="/carte">Carte des vergers</NavLink>
          {!compte && <NavLink to="/inscription">Devenir adhérent</NavLink>}
          <span className="site-nav-separateur" aria-hidden="true" />
          {compte ? (
            <>
              <Link className="bouton" to={ESPACE_PAR_PROFIL[compte.profil] ?? '/'}>Mon espace</Link>
              <button type="button" className="fantome" onClick={seDeconnecter}>Se déconnecter</button>
            </>
          ) : (
            <Link className="bouton" to="/connexion">Se connecter</Link>
          )}
        </nav>
      </div>
    </header>
  );
}

function Pied() {
  return (
    <footer className="site-pied">
      <div className="site-pied-interieur">
        <div className="site-pied-marque">
          <Logo taille={30} />
          <p>La plateforme de la coopérative oléicole : déclaration des récoltes, collectes planifiées, réception au pressoir.</p>
        </div>
        <nav aria-label="Liens du pied de page" className="site-pied-liens">
          <p className="site-pied-titre">Coopérative</p>
          <Link to="/carte">Carte des vergers</Link>
          <Link to="/inscription">Demander mon inscription</Link>
          <Link to="/connexion">Se connecter</Link>
        </nav>
        <div className="site-pied-liens">
          <p className="site-pied-titre">Employés</p>
          <a href="/intranet/">Intranet de saisie</a>
          <span className="discret">Accessible depuis le réseau de la coopérative.</span>
        </div>
      </div>
      <p className="site-pied-bas">© {new Date().getFullYear()} OliveConnect, coopérative oléicole.</p>
    </footer>
  );
}

/** ENF5 côté client : espace réservé à ses profils (le serveur contrôle aussi chaque requête). */
function Protege({ profils, children }) {
  const { compte, chargement } = useSession();
  if (chargement) return <main className="carte"><Squelette /></main>;
  if (!compte) return <Navigate to="/connexion" replace />;
  if (!profils.includes(compte.profil)) return <Navigate to={ESPACE_PAR_PROFIL[compte.profil] ?? '/'} replace />;
  return children;
}

export default function App() {
  const { pathname } = useLocation();
  // Les espaces connectés ont leur propre coquille (barre latérale) : pas d'en-tête ni de pied public
  const enEspace = Object.keys(ESPACES).some((c) => pathname === `/${c}` || pathname.startsWith(`/${c}/`));
  return (
    <>
      {!enEspace && <EnTete />}
      <div className={enEspace ? undefined : 'site-contenu'}>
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
      </div>
      {!enEspace && <Pied />}
    </>
  );
}
