// E10 « Suivi récoltes et alertes » — UC08 Suivre l'avancement de ses récoltes et alertes.
import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  Charge, Progression, Statut, Titre, dateFr, dateHeureFr, libelle, useDonnees,
} from '../../composants/commun.jsx';
import { lire } from '../../services/api.js';
import { liste } from '../../services/xml.js';

async function charger() {
  const [c, a] = await Promise.all([lire('/recoltes'), lire('/alertes')]);
  return { collectes: liste(c.collecte), alertes: liste(a.alerte) };
}

/** Avancement d'une récolte (%) : tournée en cours ou terminée, sinon étape de la demande. */
function avancement(c) {
  if (c.recolte.statut === 'TERMINEE') return 100;
  if (c.avancement) return Number(c.avancement);
  return 0;
}

export default function Suivi() {
  const [params] = useSearchParams();
  const [vue, setVue] = useState(params.get('vue') === 'alertes' ? 'alertes' : 'recoltes');
  const [choix, setChoix] = useState(null);
  const etat = useDonnees(charger);

  return (
    <main className="carte">
      <Titre ecran="E10">Suivi récoltes et alertes</Titre>
      <label className="choix-vue">Afficher
        <select value={vue} onChange={(e) => { setVue(e.target.value); setChoix(null); }}>
          <option value="recoltes">Récoltes</option>
          <option value="alertes">Alertes</option>
        </select>
      </label>
      <Charge etat={etat}>
        {({ collectes, alertes }) => {
          if (collectes.length === 0 && alertes.length === 0) return <p className="info">Aucune récolte ni alerte en cours</p>;
          const historique = vue === 'recoltes'
            ? liste(collectes.find((c) => c.recolte.id === choix)?.recolte.evenement)
            : liste(alertes.find((a) => a.id === choix)?.evenement);
          const alerte = alertes.find((a) => a.id === choix);
          return (
            <>
              {vue === 'recoltes' ? (
                <table>
                  <thead><tr><th>Verger</th><th>Type</th><th>Statut</th><th>Avancement</th></tr></thead>
                  <tbody>
                    {collectes.map((c) => (
                      <tr key={c.recolte.id} className={choix === c.recolte.id ? 'choisi' : ''} onClick={() => setChoix(c.recolte.id)}>
                        <td>{c.recolte.nomVerger}<br /><span className="discret">souhaitée le {dateFr(c.recolte.dateSouhaitee)}</span></td>
                        <td>{libelle(c.recolte.type)}</td>
                        <td className="boutons-ligne"><Statut code={c.recolte.statutDemande} />{c.recolte.statutDemande === 'VALIDEE' && <Statut code={c.recolte.statut} />}
                          {c.recolte.motifRefus && <><br /><span className="discret">Motif : {c.recolte.motifRefus}</span></>}</td>
                        <td><Progression valeur={avancement(c)} /></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              ) : (
                <table>
                  <thead><tr><th>Type</th><th>Verger</th><th>Date</th><th>Statut</th></tr></thead>
                  <tbody>
                    {alertes.map((a) => (
                      <tr key={a.id} className={choix === a.id ? 'choisi' : ''} onClick={() => setChoix(a.id)}>
                        <td>{libelle(a.type)}</td><td>{a.nomVerger}</td><td>{dateHeureFr(a.dateHeure)}</td><td><Statut code={a.statut} /></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
              {choix && (
                <section className="fiche">
                  <h2>Historique</h2>
                  {alerte?.decision && <p>Décision : {alerte.decision}</p>}
                  {alerte?.motifRejet && <p>Motif du rejet : {alerte.motifRejet}</p>}
                  <ol className="historique">
                    {historique.map((e) => <li key={e.dateHeure + e.libelle}><span className="discret">{dateHeureFr(e.dateHeure)}</span> {e.libelle}</li>)}
                  </ol>
                </section>
              )}
            </>
          );
        }}
      </Charge>
      <p><Link to="/agriculteur/collectes">Ma collecte prévue</Link></p>
    </main>
  );
}
