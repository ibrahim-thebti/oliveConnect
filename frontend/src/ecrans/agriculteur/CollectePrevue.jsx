// E08 « Ma collecte prévue » — UC06 Gérer sa collecte prévue.
import { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Charge, Retour, Statut, Titre, aujourdhui, dateFr, kg, useAction, useDonnees,
} from '../../composants/commun.jsx';
import { appeler, envoyer, lire } from '../../services/api.js';
import { NS, liste, racine } from '../../services/xml.js';

export default function CollectePrevue() {
  const etat = useDonnees(() => lire('/recoltes?prevues=true').then((c) => liste(c.collecte)));
  const [choisie, setChoisie] = useState(null);
  const [m, setM] = useState({ dateSouhaitee: '', quantiteEstimee: '' });
  const [erreur, setErreur] = useState('');
  const { retour, envoi, executer } = useAction();

  function choisir(c) {
    setChoisie(c.recolte.id);
    setM({ dateSouhaitee: '', quantiteEstimee: '' });
    setErreur('');
  }

  async function modifier(ev) {
    ev.preventDefault();
    if (!m.dateSouhaitee && !m.quantiteEstimee) {
      setErreur('Saisissez une nouvelle date ou une nouvelle quantité');
      return;
    }
    if (m.dateSouhaitee && m.dateSouhaitee < aujourdhui()) {
      setErreur('Date souhaitée invalide');
      return;
    }
    if (m.quantiteEstimee && !(Number(m.quantiteEstimee) > 0)) {
      setErreur('Quantité invalide');
      return;
    }
    setErreur('');
    await executer(() => envoyer('PUT', `/recoltes/${choisie}`, 'modificationCollecte', NS.collectes, m), etat.recharger);
  }

  async function annuler() {
    if (!window.confirm('Annuler cette collecte ?')) return;
    await executer(async () => racine(await appeler('DELETE', `/recoltes/${choisie}`)), () => {
      setChoisie(null);
      etat.recharger();
    });
  }

  return (
    <main className="carte">
      <Titre ecran="E08">Ma collecte prévue</Titre>
      <Retour retour={retour} />
      <Charge etat={etat}>
        {(collectes) => {
          const c = collectes.find((x) => x.recolte.id === choisie);
          return collectes.length === 0 ? <p className="info">Aucune collecte prévue.</p> : (
            <>
              <table>
                <thead><tr><th>Date</th><th>Verger</th><th>Tournée</th><th>Statut</th></tr></thead>
                <tbody>
                  {collectes.map((x) => (
                    <tr key={x.recolte.id} className={x.recolte.id === choisie ? 'choisi' : ''} onClick={() => choisir(x)}>
                      <td>{dateFr(x.dateTournee || x.recolte.dateSouhaitee)}</td>
                      <td>{x.recolte.nomVerger}</td>
                      <td>{x.dateTournee ? `Tournée du ${dateFr(x.dateTournee)}` : 'Non planifiée'}</td>
                      <td className="boutons-ligne"><Statut code={x.recolte.statutDemande} /> <Statut code={x.recolte.statut} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
              {c && (
                <section className="fiche">
                  <h2>{c.recolte.nomVerger}</h2>
                  <ul className="details">
                    <li>Date souhaitée : {dateFr(c.recolte.dateSouhaitee)} · quantité estimée : {kg(c.recolte.quantiteEstimee)}</li>
                    <li>Date de collecte : {c.dateTournee ? dateFr(c.dateTournee) : 'à planifier par le responsable de collecte'}</li>
                    <li>Équipe : {c.chef || '—'}{c.pressoir && ` · pressoir : ${c.pressoir}`}</li>
                    <li>Statut de la tournée : <Statut code={c.statutTournee} />
                      {c.avancement && ` (${c.avancement} %)`}</li>
                  </ul>
                  <form onSubmit={modifier} noValidate className="ligne-champs">
                    <label>Nouvelle date souhaitée
                      <input type="date" min={aujourdhui()} value={m.dateSouhaitee} onChange={(e) => setM({ ...m, dateSouhaitee: e.target.value })} />
                    </label>
                    <label>Nouvelle quantité estimée (kg)
                      <input type="number" min="1" value={m.quantiteEstimee} onChange={(e) => setM({ ...m, quantiteEstimee: e.target.value })} />
                    </label>
                    {erreur && <p className="erreur">{erreur}</p>}
                    <div className="actions">
                      <button type="submit" disabled={envoi}>Modifier la collecte</button>
                      <button type="button" className="danger" disabled={envoi} onClick={annuler}>Annuler la collecte</button>
                    </div>
                  </form>
                </section>
              )}
            </>
          );
        }}
      </Charge>
      <p><Link to="/agriculteur/suivi">Suivi de mes récoltes et alertes</Link></p>
    </main>
  );
}
