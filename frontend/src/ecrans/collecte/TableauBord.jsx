// E15 « Tableau de bord des performances » — UC13 (Responsable de collecte).
import { useState } from 'react';
import {
  Charge, Chiffre, EtatVide, Progression, Retour, Titre, aujourdhui, dateFr, kg, plusJours, useDonnees,
} from '../../composants/commun.jsx';
import Icone from '../../composants/icones.jsx';
import { lire, requete } from '../../services/api.js';
import { liste } from '../../services/xml.js';

const PERIODES = { campagne: 'Campagne en cours', '7': '7 derniers jours', '30': '30 derniers jours', libre: 'Période choisie' };

/** Graphique d'évolution : quantité réceptionnée par jour (barres SVG). */
function Graphique({ jours }) {
  if (jours.length === 0) return null;
  const max = Math.max(...jours.map((j) => Number(j.quantiteReceptionnee)), 1);
  const largeur = Math.max(320, jours.length * 48);
  return (
    <figure className="graphique">
      <svg viewBox={`0 0 ${largeur} 180`} role="img" aria-label="Quantités réceptionnées par jour">
        {jours.map((j, i) => {
          const h = (Number(j.quantiteReceptionnee) / max) * 130;
          return (
            <g key={j.date}>
              <rect x={i * 48 + 12} y={150 - h} width="28" height={h} fill="#556b2f">
                <title>{`${dateFr(j.date)} : ${kg(j.quantiteReceptionnee)}`}</title>
              </rect>
              <text x={i * 48 + 26} y="168" textAnchor="middle" fontSize="10">{dateFr(j.date).slice(0, 5)}</text>
            </g>
          );
        })}
      </svg>
      <figcaption>Quantités réceptionnées par jour</figcaption>
    </figure>
  );
}

export default function TableauBord() {
  const [f, setF] = useState({ periode: 'campagne', debut: '', fin: '', verger: '', tournee: '' });
  const [appliques, setAppliques] = useState(f);
  const [retour, setRetour] = useState(null);
  const listes = useDonnees(async () => {
    const [v, t] = await Promise.all([lire('/public/carte'), lire('/tournees')]);
    return { vergers: liste(v.vergerCarte), tournees: liste(t.tournee) };
  });

  function filtres(x) {
    let debut = x.debut;
    let fin = x.fin;
    if (x.periode === '7' || x.periode === '30') {
      fin = aujourdhui();
      debut = plusJours(fin, -Number(x.periode));
    } else if (x.periode === 'campagne') {
      debut = '';
      fin = '';
    }
    return { debut, fin, verger: x.verger, tournee: x.tournee };
  }

  const etat = useDonnees(() => lire(`/suivi${requete(filtres(appliques))}`), [appliques]);

  function appliquer(ev) {
    ev.preventDefault();
    if (f.periode === 'libre' && f.debut && f.fin && f.fin < f.debut) {
      setRetour({ succes: false, message: 'Période invalide : le début doit précéder la fin' });
      return;
    }
    setRetour(null);
    setAppliques(f);
  }

  async function exporter() {
    try {
      const r = await fetch(`/api/suivi/rapport${requete(filtres(appliques))}`, { credentials: 'same-origin' });
      if (!r.ok) throw new Error(`Export impossible (${r.status})`);
      const url = URL.createObjectURL(await r.blob());
      const a = document.createElement('a');
      a.href = url;
      a.download = 'rapport-campagne.xml';
      a.click();
      URL.revokeObjectURL(url);
      setRetour({ succes: true, message: 'Rapport XML généré' });
    } catch (e) {
      setRetour({ succes: false, message: e.message });
    }
  }

  return (
    <main className="carte large">
      <Titre ecran="E15" sousTitre="Quantités, rendements et délais de la campagne.">Tableau de bord des performances</Titre>
      <form className="filtres" onSubmit={appliquer}>
        <label>Période
          <select value={f.periode} onChange={(e) => setF({ ...f, periode: e.target.value })}>
            {Object.entries(PERIODES).map(([k, l]) => <option key={k} value={k}>{l}</option>)}
          </select>
        </label>
        {f.periode === 'libre' && (
          <>
            <label>Du<input type="date" value={f.debut} onChange={(e) => setF({ ...f, debut: e.target.value })} /></label>
            <label>Au<input type="date" value={f.fin} onChange={(e) => setF({ ...f, fin: e.target.value })} /></label>
          </>
        )}
        <label>Verger
          <select value={f.verger} onChange={(e) => setF({ ...f, verger: e.target.value })}>
            <option value="">Tous</option>
            {liste(listes.donnees?.vergers).map((v) => <option key={v.id} value={v.id}>{v.nom}</option>)}
          </select>
        </label>
        <label>Tournée
          <select value={f.tournee} onChange={(e) => setF({ ...f, tournee: e.target.value })}>
            <option value="">Toutes</option>
            {liste(listes.donnees?.tournees).map((t) => <option key={t.id} value={t.id}>{dateFr(t.date)} — {t.nomChef}</option>)}
          </select>
        </label>
        <button type="submit">Appliquer</button>
      </form>
      <Retour retour={retour} />
      <Charge etat={etat}>
        {(tb) => {
          const parTournee = liste(tb.parTournee);
          if (parTournee.length === 0) return <EtatVide icone="graphique" titre="Aucune donnée pour cette période">Choisissez une autre période ou retirez un filtre.</EtatVide>;
          return (
            <>
              <p className="discret">{tb.campagne ? `Campagne ${tb.campagne}` : ''}{tb.debut && ` depuis le ${dateFr(tb.debut)}`}{tb.fin && ` jusqu'au ${dateFr(tb.fin)}`}</p>
              <div className="grille-chiffres">
                <Chiffre icone="panier" valeur={kg(tb.quantiteRecoltee)} libelle="récoltés" />
                <Chiffre icone="goutte" valeur={kg(tb.quantiteReceptionnee)} libelle="réceptionnés" />
                <Chiffre icone="tendance" valeur={tb.rendementMoyen} unite="kg/ha" libelle="rendement moyen" />
                <Chiffre icone="camion" valeur={tb.tauxRemplissageMoyen} unite="%" libelle="remplissage des bennes" />
                <Chiffre icone="horloge" valeur={tb.delaiDeclarationCollecte} unite="j" libelle="de la déclaration à la collecte" />
                <Chiffre icone="horloge" valeur={tb.delaiCollecteReception} unite="j" libelle="de la collecte à la réception" />
              </div>
              <Graphique jours={liste(tb.parJour)} />
              <h2>Par verger</h2>
              <table>
                <thead><tr><th>Verger</th><th>Superficie</th><th>Récolté</th><th>Réceptionné</th><th>Rendement</th></tr></thead>
                <tbody>{liste(tb.parVerger).map((v) => (
                  <tr key={v.idVerger}><td>{v.nomVerger}</td><td>{v.superficie} ha</td><td>{kg(v.quantiteRecoltee)}</td>
                    <td>{kg(v.quantiteReceptionnee)}</td><td>{v.rendement} kg/ha</td></tr>))}
                </tbody>
              </table>
              <h2>Par tournée</h2>
              <table>
                <thead><tr><th>Date</th><th>Récolté</th><th>Réceptionné</th><th>Remplissage</th></tr></thead>
                <tbody>{parTournee.map((t) => (
                  <tr key={t.idTournee}><td>{dateFr(t.date)}</td><td>{kg(t.quantiteRecoltee)}</td>
                    <td>{kg(t.quantiteReceptionnee)}</td><td><Progression valeur={t.tauxRemplissage} libelle="Remplissage" /></td></tr>))}
                </tbody>
              </table>
            </>
          );
        }}
      </Charge>
      <div className="actions"><button type="button" className="secondaire-plein" onClick={exporter}><Icone nom="telecharger" /> Exporter le rapport (XML)</button></div>
    </main>
  );
}
