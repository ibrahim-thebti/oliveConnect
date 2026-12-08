// E23 « Comptes et droits » — UC21 Gérer les comptes et les droits (Administrateur).
import { useState } from 'react';
import {
  Charge, Retour, Titre, dateHeureFr, libelle, useAction, useDonnees,
} from '../../composants/commun.jsx';
import { appeler, envoyer, lire, motif } from '../../services/api.js';
import { NS, liste, racine } from '../../services/xml.js';

const PROFILS_EMPLOYES = ['RESPONSABLE_COLLECTE', 'CHEF_EQUIPE', 'RESPONSABLE_LOGISTIQUE', 'RESPONSABLE_PRESSOIR', 'ADMINISTRATEUR'];

/** Identifiant et mot de passe provisoire à transmettre au titulaire du compte (affichés une seule fois). */
function CompteCree({ c }) {
  if (!c?.compte) return null;
  return (
    <div className="succes" role="status">
      <p>{c.message}</p>
      <p>Identifiant : <strong>{c.compte.login}</strong> · mot de passe provisoire : <code>{c.motDePasseProvisoire}</code></p>
      <p className="discret">À transmettre à son titulaire ; il ne sera plus affiché.</p>
    </div>
  );
}

export default function Comptes() {
  const etat = useDonnees(() => lire('/comptes'));
  const [motifs, setMotifs] = useState({});
  const [n, setN] = useState({ identifiant: '', nom: '', prenom: '', profil: '' });
  const [erreurs, setErreurs] = useState({});
  const [cree, setCree] = useState(null);
  const { retour, envoi, executer } = useAction();

  async function poster(chemin, corps) {
    setCree(null);
    return executer(async () => racine(await appeler('POST', chemin, corps)), etat.recharger);
  }

  async function accepter(id) {
    const r = await poster(`/comptes/demandes/${id}/acceptation`);
    if (r) setCree(r);
  }

  async function refuser(id) {
    if (!motifs[id]?.trim()) {
      setErreurs({ [id]: 'Motif obligatoire' });
      return;
    }
    setErreurs({});
    await poster(`/comptes/demandes/${id}/refus`, motif(motifs[id].trim()));
  }

  async function creer(ev) {
    ev.preventDefault();
    const e = {};
    if (!n.identifiant.trim()) e.identifiant = 'Champ obligatoire';
    else if (!/^[A-Za-z0-9_.-]{1,40}$/.test(n.identifiant.trim())) e.identifiant = 'Format invalide';
    if (!n.nom.trim()) e.nom = 'Champ obligatoire';
    if (!n.profil) e.profil = 'Champ obligatoire';
    setErreurs(e);
    if (Object.keys(e).length > 0) return;
    setCree(null);
    const r = await executer(() => envoyer('POST', '/comptes', 'nouveauCompte', NS.comptes, {
      identifiant: n.identifiant.trim(), nom: n.nom.trim(), prenom: n.prenom.trim(), profil: n.profil,
    }), etat.recharger);
    if (r) {
      setCree(r);
      setN({ identifiant: '', nom: '', prenom: '', profil: '' });
    }
  }

  async function changerProfil(id, profil) {
    setCree(null);
    await executer(() => envoyer('PUT', `/comptes/${id}/profil`, 'changementProfil', NS.comptes, { profil }), etat.recharger);
  }

  return (
    <main className="carte large">
      <Titre ecran="E23">Comptes et droits</Titre>
      {cree ? <CompteCree c={cree} /> : <Retour retour={retour} />}
      <Charge etat={etat}>
        {(x) => {
          const demandes = liste(x.demandeInscription).filter((d) => d.statut === 'EN_ATTENTE');
          return (
            <>
              <h2>Demandes d'inscription en attente</h2>
              {demandes.length === 0 ? <p className="info">Aucune demande en attente.</p> : (
                <table>
                  <thead><tr><th>Demandeur</th><th>Contact</th><th>Localité</th><th>Date</th><th /></tr></thead>
                  <tbody>
                    {demandes.map((d) => (
                      <tr key={d.id}>
                        <td>{d.prenom} {d.nom}</td><td>{d.telephone}<br />{d.email}</td><td>{d.localite}</td>
                        <td>{dateHeureFr(d.dateDemande)}</td>
                        <td className="boutons-ligne">
                          <button type="button" className="petit" disabled={envoi} onClick={() => accepter(d.id)}>Accepter</button>
                          <input aria-label="Motif du refus" placeholder="Motif du refus" value={motifs[d.id] ?? ''}
                                 onChange={(e) => setMotifs({ ...motifs, [d.id]: e.target.value })} />
                          <button type="button" className="petit danger" disabled={envoi} onClick={() => refuser(d.id)}>Refuser</button>
                          {erreurs[d.id] && <span className="erreur-champ">{erreurs[d.id]}</span>}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
              <h2>Comptes</h2>
              <table>
                <thead><tr><th>Identifiant</th><th>Nom</th><th>Profil</th><th>Actif</th><th /></tr></thead>
                <tbody>
                  {liste(x.compte).map((c) => (
                    <tr key={c.id} className={c.actif === 'false' ? 'inactif' : ''}>
                      <td>{c.login}</td><td>{c.prenom} {c.nom}</td>
                      <td>
                        {c.profil === 'AGRICULTEUR' ? libelle(c.profil) : (
                          <select aria-label={`Profil de ${c.login}`} value={c.profil} disabled={envoi}
                                  onChange={(e) => changerProfil(c.id, e.target.value)}>
                            {PROFILS_EMPLOYES.map((p) => <option key={p} value={p}>{libelle(p)}</option>)}
                          </select>
                        )}
                      </td>
                      <td>{c.actif === 'false' ? 'Non' : 'Oui'}</td>
                      <td>{c.actif === 'false'
                        ? <button type="button" className="petit" disabled={envoi} onClick={() => poster(`/comptes/${c.id}/reactivation`)}>Réactiver</button>
                        : <button type="button" className="petit danger" disabled={envoi}
                                  onClick={() => window.confirm(`Désactiver le compte ${c.login} ?`) && poster(`/comptes/${c.id}/desactivation`)}>Désactiver</button>}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </>
          );
        }}
      </Charge>
      <section className="fiche">
        <h2>Créer un compte employé</h2>
        <form onSubmit={creer} noValidate className="ligne-champs">
          <label>Identifiant *
            <input value={n.identifiant} onChange={(e) => setN({ ...n, identifiant: e.target.value })} />
            {erreurs.identifiant && <span className="erreur-champ">{erreurs.identifiant}</span>}
          </label>
          <label>Nom *
            <input value={n.nom} onChange={(e) => setN({ ...n, nom: e.target.value })} />
            {erreurs.nom && <span className="erreur-champ">{erreurs.nom}</span>}
          </label>
          <label>Prénom<input value={n.prenom} onChange={(e) => setN({ ...n, prenom: e.target.value })} /></label>
          <label>Profil *
            <select value={n.profil} onChange={(e) => setN({ ...n, profil: e.target.value })}>
              <option value="">Choisir…</option>
              {PROFILS_EMPLOYES.map((p) => <option key={p} value={p}>{libelle(p)}</option>)}
            </select>
            {erreurs.profil && <span className="erreur-champ">{erreurs.profil}</span>}
          </label>
          <button type="submit" disabled={envoi}>Créer le compte</button>
        </form>
      </section>
    </main>
  );
}
