// E13 « Planifier une tournée » — UC11 Planifier une tournée de collecte (extension UC17 : calendrier).
import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  Charge, Progression, Retour, Statut, Titre, aujourdhui, dateFr, kg, libelle, plusJours, useAction, useDonnees,
} from '../../composants/commun.jsx';
import { appeler, envoyer, lire } from '../../services/api.js';
import { NS, creerXml, liste, racine } from '../../services/xml.js';

function document(date, coches, idChef, idPressoir) {
  return { date, idDemande: coches, idChef: idChef || undefined, idPressoir: idPressoir || undefined };
}

export default function Planification() {
  const [params] = useSearchParams();
  const [date, setDate] = useState(plusJours(aujourdhui(), 1));
  const prep = useDonnees(() => lire(`/tournees/preparation?date=${date}`), [date]);
  const tournees = useDonnees(() => lire('/tournees').then((t) => liste(t.tournee)));
  const [coches, setCoches] = useState([]);
  const [idPressoir, setIdPressoir] = useState('');
  const [idChef, setIdChef] = useState('');
  const [bilan, setBilan] = useState(null);
  const [erreurs, setErreurs] = useState({});
  const { retour, envoi, executer } = useAction();
  const vergerUrgent = params.get('verger');

  // E14 « Planifier une collecte urgente » : la demande du verger signalé est cochée
  useEffect(() => {
    if (!vergerUrgent || !prep.donnees) return;
    const r = liste(prep.donnees.recolte).find((x) => x.idVerger === vergerUrgent);
    if (r) setCoches((c) => (c.includes(r.id) ? c : [...c, r.id]));
  }, [vergerUrgent, prep.donnees]);

  // Bilan (étape 4) recalculé à chaque changement de sélection
  useEffect(() => {
    if (coches.length === 0) {
      setBilan(null);
      return undefined;
    }
    let actif = true;
    appeler('POST', '/tournees/evaluation', creerXml('planificationTournee', NS.collectes, document(date, coches, idChef, idPressoir)))
      .then((d) => actif && setBilan(racine(d)))
      .catch(() => actif && setBilan(null));
    return () => { actif = false; };
  }, [date, coches, idChef, idPressoir]);

  function basculer(id) {
    setCoches((c) => (c.includes(id) ? c.filter((x) => x !== id) : [...c, id]));
  }

  async function creer() {
    const e = {};
    if (coches.length === 0) e.vergers = 'Sélectionnez au moins un verger';
    if (!idPressoir) e.pressoir = 'Champ obligatoire';
    if (!idChef) e.chef = "Chef d'équipe obligatoire";
    if (!date || date < aujourdhui()) e.date = 'Date de la tournée invalide';
    setErreurs(e);
    if (Object.keys(e).length > 0) return;
    await executer(() => envoyer('POST', '/tournees', 'planificationTournee', NS.collectes, document(date, coches, idChef, idPressoir)), () => {
      setCoches([]);
      setBilan(null);
      prep.recharger();
      tournees.recharger();
    });
  }

  return (
    <main className="carte large">
      <Titre ecran="E13">Planifier une tournée</Titre>
      <label>Date de la tournée *
        <input type="date" min={aujourdhui()} value={date} onChange={(e) => { setDate(e.target.value); setCoches([]); }} />
        {erreurs.date && <span className="erreur-champ">{erreurs.date}</span>}
      </label>
      <Charge etat={prep}>
        {(p) => {
          const recoltes = liste(p.recolte);
          return (
            <>
              <h2>Demandes validées (urgentes en premier)</h2>
              {recoltes.length === 0 ? <p className="info">Aucune demande validée à planifier.</p> : (
                <table>
                  <thead><tr><th /><th>Verger</th><th>Agriculteur</th><th>Type</th><th>Date souhaitée</th><th>Quantité</th></tr></thead>
                  <tbody>
                    {recoltes.map((r) => (
                      <tr key={r.id} className={r.type === 'URGENTE' ? 'urgente' : ''}>
                        <td><input type="checkbox" aria-label={`Inclure ${r.nomVerger}`} checked={coches.includes(r.id)} onChange={() => basculer(r.id)} /></td>
                        <td>{r.nomVerger}</td><td>{r.nomAgriculteur}</td><td>{libelle(r.type)}</td>
                        <td>{dateFr(r.dateSouhaitee)}</td><td>{kg(r.quantiteEstimee)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
              {erreurs.vergers && <span className="erreur-champ">{erreurs.vergers}</span>}
              <div className="ligne-champs">
                <label>Pressoir (capacité disponible) *
                  <select value={idPressoir} onChange={(e) => setIdPressoir(e.target.value)}>
                    <option value="">Choisir…</option>
                    {liste(p.pressoir).map((x) => <option key={x.idPressoir} value={x.idPressoir}>{x.nom} — {kg(x.capacite)}</option>)}
                  </select>
                  {erreurs.pressoir && <span className="erreur-champ">{erreurs.pressoir}</span>}
                </label>
                <label>Chef d'équipe *
                  <select value={idChef} onChange={(e) => setIdChef(e.target.value)}>
                    <option value="">Choisir…</option>
                    {liste(p.chef).map((x) => <option key={x.id} value={x.id}>{x.nom}</option>)}
                  </select>
                  {erreurs.chef && <span className="erreur-champ">{erreurs.chef}</span>}
                </label>
              </div>
            </>
          );
        }}
      </Charge>
      {bilan && (
        <section className="fiche">
          <h2>Bilan</h2>
          <ul className="details">
            <li>Quantité estimée : {kg(bilan.quantiteEstimee)}</li>
            <li className={bilan.capaciteSuffisante === 'true' ? '' : 'alerte-texte'}>
              Capacité du pressoir : {bilan.capacitePressoir ? kg(bilan.capacitePressoir) : 'choisir un pressoir'}</li>
            <li className={bilan.ressourcesSuffisantes === 'true' ? '' : 'alerte-texte'}>
              Ressources disponibles : {bilan.ouvriers} ouvrier(s), {bilan.tracteurs} tracteur(s), {bilan.bennes} benne(s)
              ({kg(bilan.capaciteBennes)})</li>
            {liste(bilan.message).map((m) => <li key={m} className="alerte-texte">{m}</li>)}
          </ul>
        </section>
      )}
      <Retour retour={retour} />
      <div className="actions">
        <button type="button" disabled={envoi} onClick={creer}>Créer la tournée</button>
        <Link className="bouton secondaire-lien" to="/collecte/calendrier">Voir le calendrier des ressources</Link>
      </div>
      <h2>Tournées</h2>
      <Charge etat={tournees}>
        {(ts) => (ts.length === 0 ? <p className="info">Aucune tournée.</p> : (
          <table>
            <thead><tr><th>Date</th><th>Vergers</th><th>Chef</th><th>Pressoir</th><th>Quantité</th><th>Statut</th></tr></thead>
            <tbody>
              {ts.map((t) => (
                <tr key={t.id}>
                  <td>{dateFr(t.date)}</td>
                  <td>{liste(t.affectation).filter((a) => a.annulee !== 'true').map((a) => a.nomVerger).join(', ')}</td>
                  <td>{t.nomChef}</td><td>{t.nomPressoir}</td><td>{kg(t.quantiteEstimee)}</td>
                  <td><Statut code={t.statut} />{t.statut === 'EN_COURS' && <> <Progression valeur={t.avancement} /></>}
                    {t.statut === 'PLANIFIEE' && t.affectationsValidees !== 'true' && <><br /><span className="discret">ressources à affecter</span></>}
                    {liste(t.incident).length > 0 && <><br /><span className="alerte-texte">{liste(t.incident).length} incident(s)</span></>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        ))}
      </Charge>
    </main>
  );
}
