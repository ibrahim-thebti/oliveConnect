// E16 « Suivi terrain de la tournée » — UC14 Mettre à jour l'avancement d'une tournée (Chef d'équipe, téléphone).
import { useEffect, useState } from 'react';
import {
  Charge, Progression, Retour, Statut, Titre, aujourdhui, dateFr, dateHeureFr, kg, libelle, useAction, useDonnees,
} from '../../composants/commun.jsx';
import { appeler, envoyer, lire, motif } from '../../services/api.js';
import { NS, liste, racine, ressourcesDe } from '../../services/xml.js';

async function charger() {
  const [t, r] = await Promise.all([lire('/tournees'), lire('/ressources')]);
  return { tournees: liste(t.tournee), ressources: ressourcesDe(r) };
}

export default function Terrain() {
  const etat = useDonnees(charger);
  const [id, setId] = useState('');
  const [s, setS] = useState({ idRecolte: '', quantiteRecoltee: '', idBenne: '', statutVerger: 'EN_COURS' });
  const [observation, setObservation] = useState('');
  const [erreur, setErreur] = useState('');
  const { retour, envoi, executer } = useAction();

  // Tournée du jour par défaut (sinon la prochaine)
  useEffect(() => {
    const ts = etat.donnees?.tournees ?? [];
    if (!id && ts.length > 0) setId((ts.find((t) => t.date === aujourdhui()) ?? ts[0]).id);
  }, [etat.donnees, id]);

  const post = (chemin, corps) => executer(async () => racine(await appeler('POST', `/tournees/${id}/${chemin}`, corps)), etat.recharger);

  async function enregistrer(ev, bennes) {
    ev.preventDefault();
    const benne = bennes.find((b) => b.code === s.idBenne);
    if (!s.idRecolte || !s.idBenne) {
      setErreur('Champ obligatoire');
      return;
    }
    if (s.quantiteRecoltee === '' || Number(s.quantiteRecoltee) < 0 || (benne && Number(s.quantiteRecoltee) > Number(benne.capacite))) {
      setErreur('Quantité invalide');
      return;
    }
    setErreur('');
    await executer(() => envoyer('POST', `/tournees/${id}/avancement`, 'saisieAvancement', NS.collectes, s), etat.recharger);
  }

  async function signaler() {
    if (!observation.trim()) {
      setErreur('Observation obligatoire');
      return;
    }
    setErreur('');
    const r = await post('incidents', motif(observation.trim()));
    if (r) setObservation('');
  }

  return (
    <main className="carte">
      <Titre ecran="E16">Suivi terrain de la tournée</Titre>
      <Retour retour={retour} />
      <Charge etat={etat}>
        {({ tournees, ressources }) => {
          if (tournees.length === 0) return <p className="info">Aucune tournée à piloter.</p>;
          const t = tournees.find((x) => x.id === id) ?? tournees[0];
          const affectations = liste(t.affectation).filter((a) => a.annulee !== 'true');
          const codes = liste(t.ressource);
          const affectees = ressources.filter((r) => codes.includes(r.code));
          const bennes = affectees.filter((r) => r.type === 'BENNE');
          return (
            <>
              {tournees.length > 1 && (
                <label>Tournée
                  <select value={t.id} onChange={(e) => setId(e.target.value)}>
                    {tournees.map((x) => <option key={x.id} value={x.id}>{dateFr(x.date)} — {x.nomPressoir} ({libelle(x.statut)})</option>)}
                  </select>
                </label>
              )}
              <section className="fiche">
                <h2>Tournée du {dateFr(t.date)} — {libelle(t.statut)}</h2>
                <p>Pressoir : {t.nomPressoir} · avancement : <Progression valeur={t.avancement} /></p>
                <ul className="details">
                  {affectations.map((a) => (
                    <li key={a.idRecolte}>{a.nomVerger} — estimé {kg(a.quantiteEstimee)}
                      {a.quantiteRecoltee && ` · récolté ${kg(a.quantiteRecoltee)} (benne ${a.idBenne})`} <Statut code={a.statutVerger} /></li>
                  ))}
                </ul>
                <p>Ressources : {affectees.length === 0 ? 'non encore affectées par la logistique'
                  : affectees.map((r) => r.nom ?? r.immatriculation ?? (r.capacite ? `${r.code} (${kg(r.capacite)})` : r.code)).join(', ')}</p>
                {liste(t.incident).map((i) => <p key={i.dateHeure} className="alerte-texte">{dateHeureFr(i.dateHeure)} : {i.libelle}</p>)}
              </section>
              {t.statut === 'PLANIFIEE' && (
                <button type="button" disabled={envoi} onClick={() => post('demarrage')}>Démarrer la tournée</button>
              )}
              {t.statut === 'EN_COURS' && (
                <>
                  <form onSubmit={(ev) => enregistrer(ev, bennes)} noValidate>
                    <label>Verger
                      <select value={s.idRecolte} onChange={(e) => setS({ ...s, idRecolte: e.target.value })}>
                        <option value="">Choisir…</option>
                        {affectations.map((a) => <option key={a.idRecolte} value={a.idRecolte}>{a.nomVerger}</option>)}
                      </select>
                    </label>
                    <label>Quantité récoltée (kg)
                      <input type="number" min="0" inputMode="numeric" value={s.quantiteRecoltee}
                             onChange={(e) => setS({ ...s, quantiteRecoltee: e.target.value })} />
                    </label>
                    <label>Benne
                      <select value={s.idBenne} onChange={(e) => setS({ ...s, idBenne: e.target.value })}>
                        <option value="">Choisir…</option>
                        {bennes.map((b) => <option key={b.code} value={b.code}>{b.code} ({kg(b.capacite)})</option>)}
                      </select>
                    </label>
                    <label>Statut du verger
                      <select value={s.statutVerger} onChange={(e) => setS({ ...s, statutVerger: e.target.value })}>
                        <option value="EN_COURS">En cours</option>
                        <option value="TERMINEE">Terminée</option>
                      </select>
                    </label>
                    {erreur && <p className="erreur">{erreur}</p>}
                    <button type="submit" disabled={envoi}>Enregistrer l'avancement</button>
                  </form>
                  <label>Incident / observation
                    <textarea rows="2" value={observation} onChange={(e) => setObservation(e.target.value)} />
                  </label>
                  <div className="actions">
                    <button type="button" className="secondaire-plein" disabled={envoi} onClick={signaler}>Signaler</button>
                    <button type="button" className="danger" disabled={envoi}
                            onClick={() => window.confirm('Terminer la tournée ?') && post('fin')}>Terminer la tournée</button>
                  </div>
                </>
              )}
            </>
          );
        }}
      </Charge>
    </main>
  );
}
