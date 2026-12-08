// Application intranet de saisie (composant de l'étape 3.2, §I.8) : servie au seul réseau local de la coopérative.
// Saisie des référentiels par les employés : vergers (pour le compte d'un agriculteur), équipements, pressoirs,
// consultation des tournées. [D] Mêmes services REST et mêmes droits par profil (ENF5) que l'application web.
import { StrictMode, useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Link, Navigate, Route, Routes, useNavigate } from 'react-router-dom';
import {
  Charge, EtatVide, Progression, Retour, Squelette, Statut, dateFr, kg, useAction, useDonnees,
} from '../composants/commun.jsx';
import Coquille from '../composants/Coquille.jsx';
import Icone from '../composants/icones.jsx';
import Connexion from '../ecrans/Connexion.jsx';
import FicheVerger from '../ecrans/agriculteur/FicheVerger.jsx';
import Ressources from '../ecrans/logistique/Ressources.jsx';
import { envoyer, lire } from '../services/api.js';
import { FournisseurSession, useSession } from '../services/session.jsx';
import { NS, liste } from '../services/xml.js';
import '../styles.css';

const PAGES = [
  ['vergers', 'Vergers', ['RESPONSABLE_COLLECTE', 'ADMINISTRATEUR'], 'verger'],
  ['ressources', 'Équipements et ouvriers', ['RESPONSABLE_LOGISTIQUE'], 'personnes'],
  ['pressoirs', 'Pressoirs', ['ADMINISTRATEUR'], 'goutte'],
  ['tournees', 'Tournées', ['RESPONSABLE_COLLECTE', 'RESPONSABLE_LOGISTIQUE', 'CHEF_EQUIPE', 'RESPONSABLE_PRESSOIR', 'ADMINISTRATEUR'], 'itineraire'],
];

function pagesDe(compte) {
  return PAGES.filter(([, , p]) => p.includes(compte.profil));
}

function useAgriculteurs() {
  const { compte } = useSession();
  const [a, setA] = useState([]);
  useEffect(() => {
    // Seul l'Administrateur peut lister les comptes ; sinon l'identifiant est saisi
    if (compte?.profil !== 'ADMINISTRATEUR') return;
    lire('/comptes').then((c) => setA(liste(c.compte).filter((x) => x.profil === 'AGRICULTEUR' && x.actif !== 'false'))).catch(() => {});
  }, [compte]);
  return a;
}

function Vergers() {
  const naviguer = useNavigate();
  const etat = useDonnees(() => lire('/vergers').then((v) => liste(v.verger)));
  return (
    <main className="carte large">
      <header className="entete-page">
        <div className="entete-page-texte"><h1>Vergers</h1><p className="entete-page-sous-titre">Vergers saisis pour le compte des agriculteurs.</p></div>
        <div className="entete-page-actions"><Link className="bouton" to="/vergers/nouveau"><Icone nom="plus" /> Saisir un verger</Link></div>
      </header>
      <Charge etat={etat}>
        {(vergers) => (vergers.length === 0 ? <EtatVide icone="verger" titre="Aucun verger saisi" /> : (
          <table>
            <thead><tr><th>Nom</th><th>Agriculteur</th><th>Superficie</th><th>Variétés</th><th>Maturité</th></tr></thead>
            <tbody>
              {vergers.map((v) => (
                <tr key={v.id} onClick={() => naviguer(`/vergers/${v.id}`)}>
                  <td>{v.nom}</td><td>{v.idAgriculteur}</td><td>{v.superficie} ha</td>
                  <td>{liste(v.variete).join(', ')}</td><td>{v.niveauMaturite ? `${v.niveauMaturite} %` : '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        ))}
      </Charge>
    </main>
  );
}

function FicheVergerIntranet() {
  return <FicheVerger retourVers="/vergers" intranet agriculteurs={useAgriculteurs()} />;
}

function Pressoirs() {
  const etat = useDonnees(() => lire('/pressoirs').then((p) => liste(p.pressoir)));
  const [f, setF] = useState({ id: '', nom: '', localisation: '' });
  const [erreur, setErreur] = useState('');
  const { retour, envoi, executer } = useAction();

  async function enregistrer(ev) {
    ev.preventDefault();
    if (!f.nom.trim() || !f.localisation.trim()) {
      setErreur('Champ obligatoire');
      return;
    }
    setErreur('');
    await executer(() => envoyer(f.id ? 'PUT' : 'POST', f.id ? `/pressoirs/${f.id}` : '/pressoirs', 'pressoir', NS.pressoirs,
      { nom: f.nom.trim(), localisation: f.localisation.trim() }), () => {
      setF({ id: '', nom: '', localisation: '' });
      etat.recharger();
    });
  }

  return (
    <main className="carte large">
      <header className="entete-page"><div className="entete-page-texte"><h1>Pressoirs</h1>
        <p className="entete-page-sous-titre">Choisissez un pressoir dans la liste pour le modifier.</p></div></header>
      <Charge etat={etat}>
        {(ps) => (
          <table>
            <thead><tr><th>Nom</th><th>Localisation</th><th>Capacité disponible aujourd'hui</th></tr></thead>
            <tbody>
              {ps.map((p) => (
                <tr key={p.id} className={f.id === p.id ? 'choisi' : ''} onClick={() => setF({ id: p.id, nom: p.nom, localisation: p.localisation })}>
                  <td>{p.nom}</td><td>{p.localisation}</td><td>{p.capaciteDisponible ? kg(p.capaciteDisponible) : 'non communiquée'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </Charge>
      <h2>{f.id ? 'Modifier le pressoir' : 'Ajouter un pressoir'}</h2>
      <form onSubmit={enregistrer} noValidate className="ligne-champs">
        <label>Nom *<input value={f.nom} onChange={(e) => setF({ ...f, nom: e.target.value })} /></label>
        <label>Localisation *<input value={f.localisation} onChange={(e) => setF({ ...f, localisation: e.target.value })} /></label>
        <button type="submit" disabled={envoi}>{f.id ? 'Modifier' : 'Ajouter'}</button>
        {f.id && <button type="button" className="secondaire-plein" onClick={() => setF({ id: '', nom: '', localisation: '' })}>Nouveau</button>}
      </form>
      {erreur && <p className="erreur">{erreur}</p>}
      <Retour retour={retour} />
    </main>
  );
}

function Tournees() {
  const etat = useDonnees(() => lire('/tournees').then((t) => liste(t.tournee)));
  return (
    <main className="carte large">
      <header className="entete-page"><div className="entete-page-texte"><h1>Tournées</h1></div></header>
      <Charge etat={etat}>
        {(ts) => (ts.length === 0 ? <EtatVide icone="itineraire" titre="Aucune tournée." /> : (
          <table>
            <thead><tr><th>Date</th><th>Vergers</th><th>Chef</th><th>Pressoir</th><th>Ressources</th><th>Statut</th></tr></thead>
            <tbody>
              {ts.map((t) => (
                <tr key={t.id}>
                  <td>{dateFr(t.date)}</td>
                  <td>{liste(t.affectation).filter((a) => a.annulee !== 'true').map((a) => a.nomVerger).join(', ')}</td>
                  <td>{t.nomChef}</td><td>{t.nomPressoir}</td><td>{liste(t.ressource).join(', ') || '—'}</td>
                  <td><Statut code={t.statut} /> <Progression valeur={t.avancement} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        ))}
      </Charge>
    </main>
  );
}

function Protege({ children }) {
  const { compte, chargement } = useSession();
  if (chargement) return <main className="carte"><Squelette /></main>;
  if (!compte) return <Navigate to="/connexion" replace />;
  if (compte.profil === 'AGRICULTEUR') return <main className="carte"><p>L'application intranet est réservée aux employés de la coopérative.</p></main>;
  return children;
}

function Intranet() {
  const { compte, seDeconnecter } = useSession();
  const accueil = (c) => `/${pagesDe(c)[0]?.[0] ?? 'tournees'}`;
  const routes = (
      <Routes>
        <Route path="/connexion" element={<Connexion destination={accueil} inscription={false} />} />
        <Route path="/vergers" element={<Protege><Vergers /></Protege>} />
        <Route path="/vergers/:id" element={<Protege><FicheVergerIntranet /></Protege>} />
        <Route path="/ressources" element={<Protege><Ressources /></Protege>} />
        <Route path="/pressoirs" element={<Protege><Pressoirs /></Protege>} />
        <Route path="/tournees" element={<Protege><Tournees /></Protege>} />
        <Route path="*" element={compte ? <Navigate to={accueil(compte)} replace /> : <Navigate to="/connexion" replace />} />
      </Routes>
  );
  if (!compte || compte.profil === 'AGRICULTEUR') return routes;
  const groupes = [{ titre: 'Intranet de saisie', liens: pagesDe(compte).map(([c, l, , icone]) => ({ to: `/${c}`, libelle: l, icone })) }];
  return (
    <Coquille groupes={groupes} compte={compte} seDeconnecter={seDeconnecter} accueil={accueil(compte)} sousTitre="Intranet">
      {routes}
    </Coquille>
  );
}

createRoot(document.getElementById('racine')).render(
  <StrictMode>
    <BrowserRouter basename="/intranet">
      <FournisseurSession>
        <Intranet />
      </FournisseurSession>
    </BrowserRouter>
  </StrictMode>,
);
