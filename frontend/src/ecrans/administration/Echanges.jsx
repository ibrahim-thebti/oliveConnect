// E25 « Échanges XML » — UC23 Superviser les imports/exports XML, UC26 Valider un document XML.
import { useState } from 'react';
import {
  Charge, Retour, Titre, dateHeureFr, useAction, useDonnees,
} from '../../composants/commun.jsx';
import { appeler, lire } from '../../services/api.js';
import { liste, racine } from '../../services/xml.js';

const SOURCES = { meteo: 'Service météo / capteurs', pressoir: 'Système du pressoir', referentiels: 'Référentiels (fichier XML)' };
const SENS = { IMPORT: 'Import', EXPORT: 'Export', PRODUIT: 'Produit', RECU: 'Reçu' };

/** « Ligne 3, colonne 12 : message » -> { ligne: '3', message } (rapport de validation XSD). */
export function ligneRapport(erreur) {
  const m = /^Ligne (\d+), colonne \d+ : (.*)$/s.exec(erreur);
  return m ? { ligne: m[1], message: m[2] } : { ligne: '—', message: erreur };
}

export default function Echanges() {
  const etat = useDonnees(() => lire('/echanges').then((j) => liste(j.documentXML)));
  const [source, setSource] = useState('meteo');
  const [fichier, setFichier] = useState(null);
  const [rapport, setRapport] = useState(null);
  const [typeExport, setTypeExport] = useState('referentiels');
  const { retour, setRetour, envoi, executer } = useAction();

  async function importer() {
    setRapport(null);
    const r = await executer(async () => {
      if (source === 'referentiels') {
        if (!fichier) throw new Error('Choisissez un fichier XML');
        return racine(await appeler('POST', '/echanges/referentiels', await fichier.text()));
      }
      return racine(await appeler('POST', `/echanges/imports?source=${source}`));
    }, etat.recharger);
    const docs = liste(r?.documentXML);
    if (docs.length > 0) setRapport(docs.find((d) => d.valide !== 'true') ?? docs[0]);
  }

  async function ouvrir(id) {
    try {
      setRapport(await lire(`/echanges/${id}`));
    } catch (e) {
      setRetour({ succes: false, message: e.message });
    }
  }

  async function exporter() {
    try {
      const r = await fetch(`/api/echanges/exports/${typeExport}`, { credentials: 'same-origin' });
      if (!r.ok) throw new Error(`Export impossible (${r.status})`);
      const url = URL.createObjectURL(await r.blob());
      const a = document.createElement('a');
      a.href = url;
      a.download = `${typeExport}.xml`;
      a.click();
      URL.revokeObjectURL(url);
      setRetour({ succes: true, message: 'Export XML généré' });
      etat.recharger();
    } catch (e) {
      setRetour({ succes: false, message: e.message });
    }
  }

  return (
    <main className="carte large">
      <Titre ecran="E25">Échanges XML</Titre>
      <div className="filtres">
        <label>Source
          <select value={source} onChange={(e) => setSource(e.target.value)}>
            {Object.entries(SOURCES).map(([k, l]) => <option key={k} value={k}>{l}</option>)}
          </select>
        </label>
        {source === 'referentiels' && (
          <label>Fichier
            <input type="file" accept=".xml,application/xml,text/xml" onChange={(e) => setFichier(e.target.files[0] ?? null)} />
          </label>
        )}
        <button type="button" disabled={envoi} onClick={importer}>Lancer l'import</button>
        <label>Export
          <select value={typeExport} onChange={(e) => setTypeExport(e.target.value)}>
            <option value="referentiels">Référentiels</option>
            <option value="bilan">Bilan de campagne</option>
          </select>
        </label>
        <button type="button" className="secondaire-plein" onClick={exporter}>Exporter</button>
      </div>
      <Retour retour={retour} />
      {rapport && (
        <section className="fiche">
          <h2>Rapport de validation XSD — {rapport.typeDocument} ({rapport.source})</h2>
          <p className={rapport.valide === 'true' ? 'succes' : 'erreur'}>
            {rapport.valide === 'true' ? 'Document valide : données chargées' : 'Document invalide : non chargé (voir le rapport)'}</p>
          {liste(rapport.erreur).length > 0 && (
            <table>
              <thead><tr><th>Ligne</th><th>Message</th></tr></thead>
              <tbody>{liste(rapport.erreur).map((e) => {
                const l = ligneRapport(e);
                return <tr key={e}><td>{l.ligne}</td><td>{l.message}</td></tr>;
              })}</tbody>
            </table>
          )}
          {rapport.contenu && <details><summary>Contenu du document</summary><pre className="xml">{rapport.contenu}</pre></details>}
        </section>
      )}
      <h2>Journal des échanges</h2>
      <Charge etat={etat}>
        {(docs) => (docs.length === 0 ? <p className="info">Aucun échange journalisé.</p> : (
          <table>
            <thead><tr><th>Date</th><th>Source</th><th>Document</th><th>Sens</th><th>Statut</th></tr></thead>
            <tbody>
              {docs.map((d) => (
                <tr key={d.id} onClick={() => ouvrir(d.id)} className={rapport?.id === d.id ? 'choisi' : ''}>
                  <td>{dateHeureFr(d.dateHeure)}</td><td>{d.source}</td><td>{d.typeDocument}</td><td>{SENS[d.sens] ?? d.sens}</td>
                  <td className={d.valide === 'true' ? '' : 'alerte-texte'}>{d.valide === 'true' ? 'Valide' : 'Invalide'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        ))}
      </Charge>
    </main>
  );
}
