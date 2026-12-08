// E07 « Déclarer une récolte » — UC05, UC27 (planifiée), UC28 (urgente), UC25 (géolocalisation).
import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Charge, Retour, Titre, aujourdhui, useAction, useDonnees } from '../../composants/commun.jsx';
import { proposerPosition } from '../../composants/geolocalisation.js';
import { envoyer, lire } from '../../services/api.js';
import { NS, liste } from '../../services/xml.js';

/** [H] Motifs d'urgence proposés (la maquette prévoit une liste ; « Autre » laisse saisir le motif). */
export const MOTIFS_URGENCE = ['Maturité avancée', 'Pluie annoncée', 'Attaque de ravageurs', 'Chute des olives'];

export function controlerDeclaration(d) {
  const e = {};
  if (!d.idVerger) e.idVerger = 'Champ obligatoire';
  if (!d.dateSouhaitee || d.dateSouhaitee < aujourdhui()) e.dateSouhaitee = 'Date souhaitée invalide';
  if (!(Number(d.quantiteEstimee) > 0)) e.quantiteEstimee = 'Quantité invalide';
  if (d.type === 'URGENTE' && !d.motifUrgence.trim()) e.motifUrgence = "Motif d'urgence obligatoire";
  if (d.niveauMaturite !== '' && (Number(d.niveauMaturite) < 0 || Number(d.niveauMaturite) > 100)) {
    e.niveauMaturite = 'Niveau de maturité invalide';
  }
  return e;
}

export default function DeclarerRecolte() {
  const naviguer = useNavigate();
  const etat = useDonnees(() => lire('/vergers').then((v) => liste(v.verger)));
  const [d, setD] = useState({ idVerger: '', type: 'PLANIFIEE', dateSouhaitee: '', quantiteEstimee: '', motifUrgence: '', autreMotif: '', niveauMaturite: '' });
  const [position, setPosition] = useState('');
  const [erreurs, setErreurs] = useState({});
  const { retour, envoi, executer } = useAction();

  // UC25 : position proposée ; le verger le plus proche est présélectionné
  useEffect(() => {
    let actif = true;
    proposerPosition().then((p) => {
      if (!actif) return;
      setPosition(`${p.source === 'GPS' ? 'Position GPS' : 'Position du verger'} : ${Number(p.latitude).toFixed(4)}, ${Number(p.longitude).toFixed(4)}${p.nomVerger ? ` — ${p.nomVerger}` : ''}`);
      if (p.idVerger) setD((x) => (x.idVerger ? x : { ...x, idVerger: p.idVerger }));
    }).catch((e) => actif && setPosition(e.message));
    return () => { actif = false; };
  }, []);

  async function envoyerDeclaration(ev) {
    ev.preventDefault();
    const motif = d.motifUrgence === 'AUTRE' ? d.autreMotif : d.motifUrgence;
    const saisie = { ...d, motifUrgence: d.type === 'URGENTE' ? motif : '' };
    const e = controlerDeclaration(saisie);
    setErreurs(e);
    if (Object.keys(e).length > 0) return;
    const r = await executer(() => envoyer('POST', '/recoltes', 'declarationRecolte', NS.collectes, {
      idVerger: saisie.idVerger,
      type: saisie.type,
      dateSouhaitee: saisie.dateSouhaitee,
      quantiteEstimee: saisie.quantiteEstimee,
      motifUrgence: saisie.type === 'URGENTE' ? saisie.motifUrgence.trim() : undefined,
      niveauMaturite: saisie.type === 'URGENTE' ? saisie.niveauMaturite : undefined,
    }));
    if (r) setTimeout(() => naviguer('/agriculteur/suivi'), 1200);
  }

  return (
    <main className="carte">
      <Titre ecran="E07">Déclarer une récolte</Titre>
      <Charge etat={etat}>
        {(vergers) => (vergers.length === 0 ? (
          <p className="info">Aucun verger : <Link to="/agriculteur/vergers/nouveau">ajouter un verger</Link>.</p>
        ) : (
          <form onSubmit={envoyerDeclaration} noValidate>
            <label>Verger *
              <select value={d.idVerger} onChange={(e) => setD({ ...d, idVerger: e.target.value })}>
                <option value="">Choisir…</option>
                {vergers.map((v) => (
                  <option key={v.id} value={v.id}>{v.nom}{v.niveauMaturite ? ` — maturité ${v.niveauMaturite} %` : ''}</option>
                ))}
              </select>
              {erreurs.idVerger && <span className="erreur-champ">{erreurs.idVerger}</span>}
            </label>
            {position && <p className="discret">Position proposée par géolocalisation : {position}</p>}
            <fieldset className="radios">
              <legend>Type de récolte</legend>
              <label className="case"><input type="radio" name="type" checked={d.type === 'PLANIFIEE'}
                                             onChange={() => setD({ ...d, type: 'PLANIFIEE' })} /> Planifiée</label>
              <label className="case"><input type="radio" name="type" checked={d.type === 'URGENTE'}
                                             onChange={() => setD({ ...d, type: 'URGENTE' })} /> Urgente</label>
            </fieldset>
            <label>Date souhaitée *
              <input type="date" min={aujourdhui()} value={d.dateSouhaitee} onChange={(e) => setD({ ...d, dateSouhaitee: e.target.value })} />
              {erreurs.dateSouhaitee && <span className="erreur-champ">{erreurs.dateSouhaitee}</span>}
            </label>
            <label>Quantité estimée (kg) *
              <input type="number" min="1" value={d.quantiteEstimee} onChange={(e) => setD({ ...d, quantiteEstimee: e.target.value })} />
              {erreurs.quantiteEstimee && <span className="erreur-champ">{erreurs.quantiteEstimee}</span>}
            </label>
            {d.type === 'URGENTE' && (
              <>
                <label>Motif d'urgence *
                  <select value={d.motifUrgence} onChange={(e) => setD({ ...d, motifUrgence: e.target.value })}>
                    <option value="">Choisir…</option>
                    {MOTIFS_URGENCE.map((m) => <option key={m} value={m}>{m}</option>)}
                    <option value="AUTRE">Autre…</option>
                  </select>
                  {d.motifUrgence === 'AUTRE' && (
                    <input aria-label="Autre motif" value={d.autreMotif} onChange={(e) => setD({ ...d, autreMotif: e.target.value })} />
                  )}
                  {erreurs.motifUrgence && <span className="erreur-champ">{erreurs.motifUrgence}</span>}
                </label>
                <label>Niveau de maturité constaté (%)
                  <input type="number" min="0" max="100" value={d.niveauMaturite} onChange={(e) => setD({ ...d, niveauMaturite: e.target.value })} />
                  {erreurs.niveauMaturite && <span className="erreur-champ">{erreurs.niveauMaturite}</span>}
                </label>
              </>
            )}
            <Retour retour={retour} />
            <div className="actions">
              <button type="submit" disabled={envoi}>Envoyer la déclaration</button>
              <button type="button" className="secondaire-plein" onClick={() => naviguer('/agriculteur')}>Annuler</button>
            </div>
          </form>
        ))}
      </Charge>
    </main>
  );
}
