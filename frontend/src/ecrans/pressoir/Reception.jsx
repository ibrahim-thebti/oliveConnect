// E21 « Réception de benne » — UC19 Réceptionner une benne (Responsable du pressoir).
import { useState } from 'react';
import {
  Charge, Retour, Titre, dateFr, dateHeureFr, kg, useAction, useDonnees, useReferentiels,
} from '../../composants/commun.jsx';
import { envoyer, lire } from '../../services/api.js';
import { NS, liste } from '../../services/xml.js';

/** [H] Le compte n'est pas rattaché à un pressoir : le responsable choisit le sien (mémorisé sur l'appareil). */
export function usePressoir() {
  const [id, setId] = useState(() => localStorage.getItem('oliveconnect.pressoir') ?? '');
  const choisir = (x) => {
    localStorage.setItem('oliveconnect.pressoir', x);
    setId(x);
  };
  return [id, choisir];
}

export function ChoixPressoir({ pressoirs, valeur, onChoix }) {
  return (
    <label className="choix-vue">Pressoir
      <select value={valeur} onChange={(e) => onChoix(e.target.value)}>
        <option value="">Tous</option>
        {pressoirs.map((p) => <option key={p.id} value={p.id}>{p.nom}</option>)}
      </select>
    </label>
  );
}

export default function Reception() {
  const [idPressoir, setIdPressoir] = usePressoir();
  const { classes } = useReferentiels();
  const pressoirs = useDonnees(() => lire('/pressoirs').then((p) => liste(p.pressoir)));
  const etat = useDonnees(async () => {
    const q = idPressoir ? `?pressoir=${idPressoir}` : '';
    const [b, r] = await Promise.all([lire(`/pressoirs/bennes-attendues${q}`), lire(`/pressoirs/receptions${q}`)]);
    return { bennes: liste(b.benneAttendue), receptions: liste(r.reception) };
  }, [idPressoir]);
  const [s, setS] = useState({ cle: '', poids: '', classeQualite: '' });
  const [erreurs, setErreurs] = useState({});
  const { retour, envoi, executer } = useAction();

  async function enregistrer(ev, bennes) {
    ev.preventDefault();
    const b = bennes.find((x) => `${x.idTournee}/${x.idBenne}` === s.cle);
    const e = {};
    if (!b) e.cle = 'Champ obligatoire';
    if (!(Number(s.poids) > 0)) e.poids = 'Poids invalide';
    if (!s.classeQualite) e.classeQualite = 'Champ obligatoire';
    setErreurs(e);
    if (Object.keys(e).length > 0) return;
    await executer(() => envoyer('POST', '/pressoirs/receptions', 'saisieReception', NS.collectes, {
      idTournee: b.idTournee, idBenne: b.idBenne, poids: s.poids, classeQualite: s.classeQualite,
    }), () => {
      setS({ cle: '', poids: '', classeQualite: '' });
      etat.recharger();
    });
  }

  return (
    <main className="carte large">
      <Titre ecran="E21">Réception de benne</Titre>
      <ChoixPressoir pressoirs={liste(pressoirs.donnees)} valeur={idPressoir} onChoix={setIdPressoir} />
      <Retour retour={retour} />
      <Charge etat={etat}>
        {({ bennes, receptions }) => (
          <>
            <h2>Bennes attendues</h2>
            {bennes.length === 0 ? <p className="info">Aucune benne attendue.</p> : (
              <table>
                <thead><tr><th>Tournée</th><th>Benne</th><th>Verger</th><th>Récolté</th></tr></thead>
                <tbody>
                  {bennes.map((b) => (
                    <tr key={`${b.idTournee}/${b.idBenne}`} className={s.cle === `${b.idTournee}/${b.idBenne}` ? 'choisi' : ''}
                        onClick={() => setS({ ...s, cle: `${b.idTournee}/${b.idBenne}` })}>
                      <td>{dateFr(b.dateTournee)} — {b.nomPressoir}</td><td>{b.idBenne} ({kg(b.capacite)})</td>
                      <td>{liste(b.verger).join(', ')}</td><td>{kg(b.quantiteRecoltee)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
            <form onSubmit={(ev) => enregistrer(ev, bennes)} noValidate className="ligne-champs">
              <label>Benne
                <select value={s.cle} onChange={(e) => setS({ ...s, cle: e.target.value })}>
                  <option value="">Choisir…</option>
                  {bennes.map((b) => <option key={`${b.idTournee}/${b.idBenne}`} value={`${b.idTournee}/${b.idBenne}`}>{b.idBenne} — tournée du {dateFr(b.dateTournee)}</option>)}
                </select>
                {erreurs.cle && <span className="erreur-champ">{erreurs.cle}</span>}
              </label>
              <label>Poids net (kg) *
                <input type="number" min="1" value={s.poids} onChange={(e) => setS({ ...s, poids: e.target.value })} />
                {erreurs.poids && <span className="erreur-champ">{erreurs.poids}</span>}
              </label>
              <label>Qualité *
                <select value={s.classeQualite} onChange={(e) => setS({ ...s, classeQualite: e.target.value })}>
                  <option value="">Choisir…</option>
                  {classes.map((c) => <option key={c.code} value={c.code}>{c.libelle}</option>)}
                </select>
                {erreurs.classeQualite && <span className="erreur-champ">{erreurs.classeQualite}</span>}
              </label>
              <button type="submit" disabled={envoi}>Enregistrer la réception</button>
            </form>
            <h2>Réceptions</h2>
            {receptions.length === 0 ? <p className="info">Aucune réception.</p> : (
              <table>
                <thead><tr><th>Date</th><th>Benne</th><th>Poids</th><th>Qualité</th><th>Remplissage</th><th>Bordereau</th></tr></thead>
                <tbody>
                  {receptions.map((r) => (
                    <tr key={r.id}>
                      <td>{dateHeureFr(r.dateHeure)}</td><td>{r.idBenne}</td><td>{kg(r.poids)}</td>
                      <td>{classes.find((c) => c.code === r.classeQualite)?.libelle ?? r.classeQualite}</td>
                      <td>{r.tauxRemplissage} %</td><td>{r.bordereauTransmis === 'true' ? 'Envoyé' : 'Envoi différé'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </>
        )}
      </Charge>
    </main>
  );
}
