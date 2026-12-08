// E22 « Capacité de traitement » — UC20 Communiquer la capacité de traitement.
import { useState } from 'react';
import {
  Charge, Chiffre, Progression, Retour, Statut, Titre, aujourdhui, dateFr, kg, libelle, useAction, useDonnees,
} from '../../composants/commun.jsx';
import { envoyer, lire } from '../../services/api.js';
import { NS, liste } from '../../services/xml.js';
import { usePressoir } from './Reception.jsx';

export default function Capacite() {
  const [idPressoir, setIdPressoir] = usePressoir();
  const etat = useDonnees(async () => {
    const [p, t] = await Promise.all([lire('/pressoirs'), lire('/tournees')]);
    return { pressoirs: liste(p.pressoir), tournees: liste(t.tournee) };
  });
  const [c, setC] = useState({ capacite: '', date: aujourdhui() });
  const [erreurs, setErreurs] = useState({});
  const { retour, envoi, executer } = useAction();

  async function communiquer(ev) {
    ev.preventDefault();
    const e = {};
    if (!idPressoir) e.pressoir = 'Champ obligatoire';
    if (c.capacite === '' || Number(c.capacite) < 0) e.capacite = 'Capacité invalide';
    if (!c.date) e.date = 'Champ obligatoire';
    setErreurs(e);
    if (Object.keys(e).length > 0) return;
    await executer(() => envoyer('POST', '/pressoirs/capacites', 'capacitePressoir', NS.pressoirs, {
      idPressoir, date: c.date, capacite: c.capacite,
    }), etat.recharger);
  }

  return (
    <main className="carte">
      <Titre ecran="E22">Capacité de traitement</Titre>
      <Charge etat={etat}>
        {({ pressoirs, tournees }) => {
          const p = pressoirs.find((x) => x.id === idPressoir);
          const prevues = tournees.filter((t) => t.idPressoir === idPressoir && t.statut !== 'TERMINEE');
          return (
            <>
              <label className="choix-vue">Pressoir *
                <select value={idPressoir} onChange={(e) => setIdPressoir(e.target.value)}>
                  <option value="">Choisir…</option>
                  {pressoirs.map((x) => <option key={x.id} value={x.id}>{x.nom}</option>)}
                </select>
                {erreurs.pressoir && <span className="erreur-champ">{erreurs.pressoir}</span>}
              </label>
              {p && (
                <section className="fiche">
                  <h2>{p.nom}</h2>
                  <div className="grille-chiffres">
                    <Chiffre icone="jauge" valeur={p.capaciteDisponible ? kg(p.capaciteDisponible) : 'non communiquée'} libelle="capacité disponible aujourd'hui" />
                    <Chiffre icone="itineraire" valeur={prevues.length} libelle="tournées prévues" />
                  </div>
                  <ul className="details">
                    {liste(p.capaciteTraitement).slice(-5).reverse().map((x) => <li key={x.date}>Depuis le {dateFr(x.date)} : {kg(x.capacite)} / jour</li>)}
                  </ul>
                  <h3>Réceptions prévues</h3>
                  {prevues.length === 0 ? <p className="discret">Aucune tournée prévue.</p> : (
                    <ul className="details">{prevues.map((t) => (
                      <li key={t.id}>{dateFr(t.date)} : {kg(t.quantiteEstimee)} <Statut code={t.statut} />
                        {Number(p.capaciteDisponible) > 0 && (
                          <><br /><Progression valeur={Math.round((Number(t.quantiteEstimee) / Number(p.capaciteDisponible)) * 100)}
                                              libelle="Part de la capacité du jour" /> <span className="discret">de la capacité du jour</span></>
                        )}
                      </li>))}
                    </ul>
                  )}
                </section>
              )}
            </>
          );
        }}
      </Charge>
      <form onSubmit={communiquer} noValidate className="ligne-champs">
        <label>Capacité disponible (kg/jour) *
          <input type="number" min="0" value={c.capacite} onChange={(e) => setC({ ...c, capacite: e.target.value })} />
          {erreurs.capacite && <span className="erreur-champ">{erreurs.capacite}</span>}
        </label>
        <label>Date *
          <input type="date" value={c.date} onChange={(e) => setC({ ...c, date: e.target.value })} />
          {erreurs.date && <span className="erreur-champ">{erreurs.date}</span>}
        </label>
        <button type="submit" disabled={envoi}>Communiquer la capacité</button>
      </form>
      <Retour retour={retour} />
    </main>
  );
}
