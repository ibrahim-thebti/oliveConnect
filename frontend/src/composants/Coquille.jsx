// Coquille des espaces connectés (application web et intranet) : barre latérale repliable groupée par espace,
// barre du haut (fil d'Ariane, notifications, menu du compte). Sur téléphone, la barre latérale devient un tiroir.
import { useEffect, useRef, useState } from 'react';
import { Link, NavLink, useLocation } from 'react-router-dom';
import { libelle } from './commun.jsx';
import Icone, { Logo } from './icones.jsx';

const CLE_REPLIEE = 'oliveconnect.barre-repliee';

function initiales(compte) {
  return `${compte.prenom?.[0] ?? ''}${compte.nom?.[0] ?? ''}`.toUpperCase() || '?';
}

function MenuCompte({ compte, seDeconnecter }) {
  const [ouvert, setOuvert] = useState(false);
  const zone = useRef(null);
  useEffect(() => {
    if (!ouvert) return undefined;
    const fermer = (e) => {
      if (e.key === 'Escape' || (e.type === 'mousedown' && !zone.current?.contains(e.target))) setOuvert(false);
    };
    document.addEventListener('keydown', fermer);
    document.addEventListener('mousedown', fermer);
    return () => { document.removeEventListener('keydown', fermer); document.removeEventListener('mousedown', fermer); };
  }, [ouvert]);
  return (
    <div className="menu-compte" ref={zone}>
      <button type="button" className="bouton-compte" aria-expanded={ouvert} aria-haspopup="menu" onClick={() => setOuvert(!ouvert)}>
        <span className="avatar" aria-hidden="true">{initiales(compte)}</span>
        <span className="bouton-compte-texte">
          <span className="bouton-compte-nom">{compte.prenom} {compte.nom}</span>
          <span className="bouton-compte-role">{libelle(compte.profil)}</span>
        </span>
        <Icone nom="chevronBas" taille={16} />
      </button>
      {ouvert && (
        <div className="menu-deroulant" role="menu">
          <div className="menu-deroulant-entete">
            <strong>{compte.prenom} {compte.nom}</strong>
            <span>{compte.login}</span>
          </div>
          <button type="button" role="menuitem" className="menu-deroulant-item" onClick={seDeconnecter}>
            <Icone nom="sortie" /> Se déconnecter
          </button>
        </div>
      )}
    </div>
  );
}

/**
 * groupes : [{ titre, liens: [{ to, libelle, icone, end, badge }] }] ; notifications : { to, nonLues } (facultatif).
 */
export default function Coquille({ groupes, compte, seDeconnecter, accueil, sousTitre, notifications, children }) {
  const { pathname } = useLocation();
  const [repliee, setRepliee] = useState(() => localStorage.getItem(CLE_REPLIEE) === 'oui');
  const [tiroir, setTiroir] = useState(false);

  useEffect(() => { setTiroir(false); }, [pathname]);
  useEffect(() => {
    if (!tiroir) return undefined;
    const fermer = (e) => e.key === 'Escape' && setTiroir(false);
    document.addEventListener('keydown', fermer);
    return () => document.removeEventListener('keydown', fermer);
  }, [tiroir]);

  function basculer() {
    localStorage.setItem(CLE_REPLIEE, repliee ? 'non' : 'oui');
    setRepliee(!repliee);
  }

  // Page courante (fil d'Ariane) : le lien le plus précis qui contient l'adresse
  const tous = groupes.flatMap((g) => g.liens.map((l) => ({ ...l, groupe: g.titre })));
  const courant = tous
    .filter((l) => pathname === l.to || pathname.startsWith(`${l.to}/`))
    .sort((a, b) => b.to.length - a.to.length)[0];

  return (
    <div className={`coquille${repliee ? ' repliee' : ''}${tiroir ? ' tiroir-ouvert' : ''}`}>
      <a className="lien-evitement" href="#contenu">Aller au contenu</a>
      <aside className="barre-laterale" aria-label="Navigation principale">
        <div className="barre-laterale-tete">
          <Link to={accueil} className="barre-laterale-marque" title="OliveConnect">
            <Logo taille={34} texte={!repliee || tiroir} sousTitre={sousTitre} />
          </Link>
          <button type="button" className="bouton-icone seulement-mobile" aria-label="Fermer le menu" onClick={() => setTiroir(false)}>
            <Icone nom="fermer" />
          </button>
        </div>
        <nav className="barre-laterale-nav">
          {groupes.map((g) => (
            <div key={g.titre} className="nav-groupe">
              <p className="nav-groupe-titre">{g.titre}</p>
              <ul>
                {g.liens.map((l) => (
                  <li key={l.to}>
                    <NavLink to={l.to} end={l.end} className="nav-lien" title={repliee ? l.libelle : undefined}>
                      <Icone nom={l.icone} taille={19} />
                      <span className="nav-lien-texte">{l.libelle}</span>
                      {l.badge > 0 && <span className="nav-badge" aria-label={`${l.badge} non lues`}>{l.badge}</span>}
                    </NavLink>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </nav>
        <button type="button" className="bouton-replier seulement-bureau" onClick={basculer}
                aria-label={repliee ? 'Déplier le menu' : 'Replier le menu'} aria-pressed={repliee}>
          <Icone nom="panneau" />
          <span className="nav-lien-texte">Replier le menu</span>
        </button>
      </aside>
      <div className="voile" aria-hidden="true" onClick={() => setTiroir(false)} />

      <div className="coquille-principale">
        <header className="barre-haut">
          <button type="button" className="bouton-icone seulement-mobile" aria-label="Ouvrir le menu" aria-expanded={tiroir}
                  onClick={() => setTiroir(true)}>
            <Icone nom="menu" />
          </button>
          <nav className="fil-ariane" aria-label="Fil d'Ariane">
            <span className="fil-ariane-espace">{courant?.groupe ?? groupes[0]?.titre}</span>
            {courant && (
              <>
                <Icone nom="chevronDroite" taille={14} />
                <span aria-current="page">{courant.libelle}</span>
              </>
            )}
          </nav>
          <div className="barre-haut-droite">
            {notifications && (
              <Link to={notifications.to} className="bouton-icone cloche"
                    aria-label={notifications.nonLues > 0 ? `Notifications, ${notifications.nonLues} non lues` : 'Notifications'}>
                <Icone nom="cloche" taille={20} />
                {notifications.nonLues > 0 && <span className="cloche-compte">{notifications.nonLues > 9 ? '9+' : notifications.nonLues}</span>}
              </Link>
            )}
            <MenuCompte compte={compte} seDeconnecter={seDeconnecter} />
          </div>
        </header>
        <div className="app-contenu" id="contenu" tabIndex={-1}>
          {children}
        </div>
      </div>
    </div>
  );
}
