// E24 « Paramètres » — UC22 Paramétrer le système (Administrateur).
import { useEffect, useState } from 'react';
import {
  Retour, Titre, dateHeureFr, oublierAccueil, useAction,
} from '../../composants/commun.jsx';
import { envoyer, lire } from '../../services/api.js';
import { NS, liste } from '../../services/xml.js';

function ListeReference({ titre, valeurs, onChange, codesFixes = false }) {
  const modifier = (i, champ, v) => onChange(valeurs.map((x, j) => (j === i ? { ...x, [champ]: v } : x)));
  return (
    <fieldset>
      <legend>{titre}</legend>
      <table>
        <thead><tr><th>Code</th><th>Libellé</th><th /></tr></thead>
        <tbody>
          {valeurs.map((r, i) => (
            // eslint-disable-next-line react/no-array-index-key
            <tr key={i}>
              <td>{codesFixes ? r.code : <input aria-label="Code" value={r.code} onChange={(e) => modifier(i, 'code', e.target.value)} />}</td>
              <td><input aria-label="Libellé" value={r.libelle} onChange={(e) => modifier(i, 'libelle', e.target.value)} /></td>
              <td>{!codesFixes && <button type="button" className="petit danger" onClick={() => onChange(valeurs.filter((_, j) => j !== i))}>Retirer</button>}</td>
            </tr>
          ))}
        </tbody>
      </table>
      {!codesFixes && <button type="button" className="petit" onClick={() => onChange([...valeurs, { code: '', libelle: '' }])}>Ajouter</button>}
    </fieldset>
  );
}

export default function Parametres() {
  const [p, setP] = useState(null);
  const [erreur, setErreur] = useState('');
  const [rubrique, setRubrique] = useState(0);
  const { retour, setRetour, envoi, executer } = useAction();

  function charger() {
    lire('/parametres').then((x) => setP({
      variete: liste(x.variete),
      typeAlerte: liste(x.typeAlerte),
      classeQualite: liste(x.classeQualite),
      seuilMaturite: x.seuilMaturite,
      frequenceImportHeures: x.frequenceImportHeures,
      rubrique: liste(x.rubrique),
      modification: liste(x.modification),
    })).catch((e) => setRetour({ succes: false, message: e.message }));
  }
  useEffect(charger, [setRetour]);

  async function enregistrer(ev) {
    ev.preventDefault();
    const seuil = Number(p.seuilMaturite);
    const frequence = Number(p.frequenceImportHeures);
    const listes = [...p.variete, ...p.typeAlerte, ...p.classeQualite];
    if (!Number.isInteger(seuil) || seuil < 0 || seuil > 100 || !Number.isInteger(frequence) || frequence <= 0 || frequence > 168
        || listes.some((r) => !r.code.trim() || !r.libelle.trim()) || p.variete.length === 0 || p.classeQualite.length === 0) {
      setErreur('Valeur hors plage');
      return;
    }
    setErreur('');
    await executer(() => envoyer('PUT', '/parametres', 'parametres', NS.commun, {
      variete: p.variete.map((r) => ({ code: r.code.trim(), libelle: r.libelle.trim() })),
      typeAlerte: p.typeAlerte.map((r) => ({ code: r.code, libelle: r.libelle.trim() })),
      classeQualite: p.classeQualite.map((r) => ({ code: r.code.trim(), libelle: r.libelle.trim() })),
      seuilMaturite: seuil,
      frequenceImportHeures: frequence,
      rubrique: p.rubrique.map((r) => ({ ecran: r.ecran, titre: r.titre.trim(), texte: r.texte.trim() })),
    }), () => {
      oublierAccueil();
      charger();
    });
  }

  if (!p) return <main className="carte"><Titre ecran="E24">Paramètres</Titre><Retour retour={retour} /></main>;
  const r = p.rubrique[rubrique];
  return (
    <main className="carte large">
      <Titre ecran="E24">Paramètres</Titre>
      <form onSubmit={enregistrer} noValidate>
        <div className="colonnes">
          <ListeReference titre="Variétés d'olives" valeurs={p.variete} onChange={(v) => setP({ ...p, variete: v })} />
          <ListeReference titre="Types d'alerte" valeurs={p.typeAlerte} codesFixes onChange={(v) => setP({ ...p, typeAlerte: v })} />
          <ListeReference titre="Classes de qualité" valeurs={p.classeQualite} onChange={(v) => setP({ ...p, classeQualite: v })} />
        </div>
        <div className="ligne-champs">
          <label>Seuil de maturité (%)
            <input type="number" min="0" max="100" value={p.seuilMaturite} onChange={(e) => setP({ ...p, seuilMaturite: e.target.value })} />
          </label>
          <label>Fréquence des imports XML (heures)
            <input type="number" min="1" max="168" value={p.frequenceImportHeures} onChange={(e) => setP({ ...p, frequenceImportHeures: e.target.value })} />
          </label>
        </div>
        <fieldset>
          <legend>Contenus d'aide</legend>
          <select aria-label="Écran" value={rubrique} onChange={(e) => setRubrique(Number(e.target.value))}>
            {p.rubrique.map((x, i) => <option key={x.ecran} value={i}>{x.ecran} — {x.titre}</option>)}
          </select>
          {r && (
            <>
              <label>Titre<input value={r.titre} onChange={(e) => setP({ ...p, rubrique: p.rubrique.map((x, i) => (i === rubrique ? { ...x, titre: e.target.value } : x)) })} /></label>
              <label>Texte<textarea rows="3" value={r.texte} onChange={(e) => setP({ ...p, rubrique: p.rubrique.map((x, i) => (i === rubrique ? { ...x, texte: e.target.value } : x)) })} /></label>
            </>
          )}
        </fieldset>
        {erreur && <p className="erreur">{erreur}</p>}
        <Retour retour={retour} />
        <button type="submit" disabled={envoi}>Enregistrer</button>
      </form>
      {p.modification.length > 0 && (
        <section className="fiche">
          <h2>Historique des modifications</h2>
          <ol className="historique">{p.modification.slice().reverse().map((m) => <li key={m.dateHeure}><span className="discret">{dateHeureFr(m.dateHeure)}</span> {m.libelle}</li>)}</ol>
        </section>
      )}
    </main>
  );
}
