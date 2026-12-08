// E18 « Affectation des ressources » — UC16 Affecter les ressources à une tournée.
import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  Charge, Retour, Titre, dateFr, kg, libelle, useAction, useDonnees,
} from '../../composants/commun.jsx';
import { appeler, lire } from '../../services/api.js';
import { liste, racine, ressourcesDe } from '../../services/xml.js';

function description(r) {
  if (r.type === 'OUVRIER') return r.nom;
  if (r.type === 'TRACTEUR') return r.immatriculation;
  if (r.type === 'BENNE') return kg(r.capacite);
  return `${libelle(r.typeMateriel)} (stock ${r.quantiteStock})`;
}

export default function Affectations({ calendrier = '/logistique/calendrier' }) {
  const [params] = useSearchParams();
  const tournees = useDonnees(() => lire('/ressources/affectations').then((t) => liste(t.tournee)));
  const [id, setId] = useState(params.get('tournee') ?? '');
  const besoins = useDonnees(() => (id ? lire(`/ressources/affectations/${id}`) : Promise.resolve(null)), [id]);
  const { retour, envoi, executer } = useAction();
  const [cumul, setCumul] = useState(null);

  useEffect(() => {
    if (!id && tournees.donnees?.length > 0) setId(tournees.donnees[0].id);
  }, [tournees.donnees, id]);

  async function basculer(r, affectee) {
    const res = await executer(async () => racine(await appeler(affectee ? 'DELETE' : 'POST', `/ressources/affectations/${id}/${r.code}`)),
      besoins.recharger);
    if (res) setCumul(res);
  }

  async function valider() {
    await executer(async () => racine(await appeler('POST', `/ressources/affectations/${id}/validation`)), () => {
      besoins.recharger();
      tournees.recharger();
    });
  }

  return (
    <main className="carte large">
      <Titre ecran="E18">Affectation des ressources</Titre>
      <Charge etat={tournees}>
        {(ts) => (ts.length === 0 ? <p className="info">Aucune tournée planifiée.</p> : (
          <label>Tournée planifiée
            <select value={id} onChange={(e) => { setId(e.target.value); setCumul(null); }}>
              {ts.map((t) => <option key={t.id} value={t.id}>{dateFr(t.date)} — {t.nomChef} · {kg(t.quantiteEstimee)}
                {t.affectationsValidees === 'true' ? ' (validée)' : ''}</option>)}
            </select>
          </label>
        ))}
      </Charge>
      {id && (
        <Charge etat={besoins}>
          {(b) => {
            if (!b) return null;
            const affectees = ressourcesDe(b.affectees);
            const disponibles = ressourcesDe(b.disponibles);
            const toutes = [...affectees.map((r) => ({ ...r, affectee: true })), ...disponibles];
            const capacite = Number(cumul?.capaciteCumulee ?? b.capaciteCumulee);
            const suffisant = capacite >= Number(b.quantiteEstimee);
            return (
              <>
                <section className="fiche">
                  <h2>Besoins du {dateFr(b.date)}</h2>
                  <ul className="details">{liste(b.verger).map((v) => <li key={v}>{v}</li>)}</ul>
                  <p className={suffisant ? '' : 'alerte-texte'}>
                    Capacité cumulée des bennes : {kg(capacite)} / quantité estimée : {kg(b.quantiteEstimee)}</p>
                </section>
                <table>
                  <thead><tr><th /><th>Ressource</th><th>Type</th><th>Caractéristique</th></tr></thead>
                  <tbody>
                    {toutes.map((r) => (
                      <tr key={r.code}>
                        <td><input type="checkbox" aria-label={`Affecter ${r.code}`} checked={Boolean(r.affectee)} disabled={envoi}
                                   onChange={() => basculer(r, r.affectee)} /></td>
                        <td>{r.code}</td><td>{libelle(r.type)}</td><td>{description(r)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                <p className="discret">Seules les ressources disponibles à la date de la tournée sont proposées.</p>
                <div className="actions">
                  <button type="button" disabled={envoi} onClick={valider}>Valider les affectations</button>
                  <Link className="bouton secondaire-lien" to={calendrier}>Calendrier</Link>
                </div>
              </>
            );
          }}
        </Charge>
      )}
      <Retour retour={retour} />
    </main>
  );
}
