// E20 « Approvisionnements en matériel » — UC18 Gérer les approvisionnements en matériel.
import { useState } from 'react';
import {
  Charge, Retour, Statut, Titre, aujourdhui, dateFr, libelle, useAction, useDonnees,
} from '../../composants/commun.jsx';
import { appeler, envoyer, lire } from '../../services/api.js';
import { NS, liste, racine } from '../../services/xml.js';

export default function Approvisionnements() {
  const etat = useDonnees(() => lire('/ressources/approvisionnements'));
  const [a, setA] = useState({ codeMateriel: '', quantite: '', datePrevue: '' });
  const [erreurs, setErreurs] = useState({});
  const { retour, envoi, executer } = useAction();

  async function creer(ev) {
    ev.preventDefault();
    const e = {};
    if (!a.codeMateriel) e.codeMateriel = 'Champ obligatoire';
    if (!(Number(a.quantite) > 0) || !Number.isInteger(Number(a.quantite))) e.quantite = 'Quantité invalide';
    if (!a.datePrevue) e.datePrevue = 'Champ obligatoire';
    setErreurs(e);
    if (Object.keys(e).length > 0) return;
    await executer(() => envoyer('POST', '/ressources/approvisionnements', 'approvisionnement', NS.ressources, a), () => {
      setA({ codeMateriel: '', quantite: '', datePrevue: '' });
      etat.recharger();
    });
  }

  async function recevoir(id) {
    await executer(async () => racine(await appeler('POST', `/ressources/approvisionnements/${id}/reception`)), etat.recharger);
  }

  return (
    <main className="carte large">
      <Titre ecran="E20">Approvisionnements en matériel</Titre>
      <Retour retour={retour} />
      <Charge etat={etat}>
        {(x) => {
          const materiels = liste(x.materiel);
          const besoins = liste(x.besoin);
          return (
            <>
              <h2>Stock et besoins des tournées planifiées</h2>
              <table>
                <thead><tr><th>Matériel</th><th>Stock</th><th>Besoin</th></tr></thead>
                <tbody>
                  {materiels.map((m) => {
                    const besoin = Number(besoins.find((b) => b.type === m.type)?.quantite ?? 0);
                    return (
                      <tr key={m.code} className={Number(m.quantiteStock) < besoin ? 'urgente' : ''}>
                        <td>{m.code} ({libelle(m.type)})</td><td>{m.quantiteStock}</td><td>{besoin}</td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
              <form onSubmit={creer} noValidate className="ligne-champs">
                <label>Matériel *
                  <select value={a.codeMateriel} onChange={(e) => setA({ ...a, codeMateriel: e.target.value })}>
                    <option value="">Choisir…</option>
                    {materiels.map((m) => <option key={m.code} value={m.code}>{m.code} ({libelle(m.type)})</option>)}
                  </select>
                  {erreurs.codeMateriel && <span className="erreur-champ">{erreurs.codeMateriel}</span>}
                </label>
                <label>Quantité *
                  <input type="number" min="1" step="1" value={a.quantite} onChange={(e) => setA({ ...a, quantite: e.target.value })} />
                  {erreurs.quantite && <span className="erreur-champ">{erreurs.quantite}</span>}
                </label>
                <label>Date prévue *
                  <input type="date" min={aujourdhui()} value={a.datePrevue} onChange={(e) => setA({ ...a, datePrevue: e.target.value })} />
                  {erreurs.datePrevue && <span className="erreur-champ">{erreurs.datePrevue}</span>}
                </label>
                <button type="submit" disabled={envoi}>Créer l'approvisionnement</button>
              </form>
              <h2>Approvisionnements</h2>
              {liste(x.approvisionnement).length === 0 ? <p className="info">Aucun approvisionnement.</p> : (
                <table>
                  <thead><tr><th>Matériel</th><th>Quantité</th><th>Date prévue</th><th>Statut</th><th /></tr></thead>
                  <tbody>
                    {liste(x.approvisionnement).map((p) => (
                      <tr key={p.id}>
                        <td>{p.codeMateriel}</td><td>{p.quantite}</td><td>{dateFr(p.datePrevue)}</td><td><Statut code={p.statut} /></td>
                        <td>{p.statut === 'PREVU' && <button type="button" className="petit" disabled={envoi} onClick={() => recevoir(p.id)}>Confirmer la réception</button>}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
            </>
          );
        }}
      </Charge>
    </main>
  );
}
