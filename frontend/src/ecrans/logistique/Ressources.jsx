// E17 « Gestion des ressources » — UC15 Gérer les ressources (Responsable logistique ; aussi dans l'intranet).
import { useState } from 'react';
import {
  Charge, Retour, Titre, aujourdhui, dateFr, kg, libelle, useAction, useDonnees,
} from '../../composants/commun.jsx';
import { envoyer, lire } from '../../services/api.js';
import { NS, ressourcesDe } from '../../services/xml.js';

const TYPES = { OUVRIER: 'ouvrier', TRACTEUR: 'tracteur', BENNE: 'benne', MATERIEL: 'materiel' };
const VIDE = { code: '', disponible: true, nom: '', telephone: '', immatriculation: '', capacite: '', typeMateriel: 'FILET', quantiteStock: '' };

function caracteristique(r) {
  switch (r.type) {
    case 'OUVRIER': return `${r.nom} · ${r.telephone}`;
    case 'TRACTEUR': return r.immatriculation;
    case 'BENNE': return `capacité ${kg(r.capacite)}`;
    default: return `${libelle(r.typeMateriel)} · stock ${r.quantiteStock}`;
  }
}

/** Document XML de la ressource (ordre de la séquence du schéma ressources.xsd). */
function document(type, f) {
  const base = { code: f.code.trim(), disponible: f.disponible };
  switch (type) {
    case 'OUVRIER': return { ...base, nom: f.nom.trim(), telephone: f.telephone.replace(/\s/g, '') };
    case 'TRACTEUR': return { ...base, immatriculation: f.immatriculation.trim() };
    case 'BENNE': return { ...base, capacite: f.capacite };
    default: return { ...base, type: f.typeMateriel, quantiteStock: f.quantiteStock || 0 };
  }
}

function controler(type, f) {
  const e = {};
  if (!f.code.trim()) e.code = 'Champ obligatoire';
  if (type === 'OUVRIER' && !f.nom.trim()) e.car = 'Champ obligatoire';
  if (type === 'OUVRIER' && !/^\+?[0-9]{8,15}$/.test(f.telephone.replace(/\s/g, ''))) e.car = 'Format invalide';
  if (type === 'TRACTEUR' && !f.immatriculation.trim()) e.car = 'Champ obligatoire';
  if (type === 'BENNE' && !(Number(f.capacite) > 0)) e.car = 'Capacité invalide';
  if (type === 'MATERIEL' && f.quantiteStock !== '' && Number(f.quantiteStock) < 0) e.car = 'Quantité invalide';
  return e;
}

export default function Ressources() {
  const [type, setType] = useState('OUVRIER');
  const etat = useDonnees(() => lire(`/ressources?type=${type}`).then(ressourcesDe), [type]);
  const [f, setF] = useState(VIDE);
  const [edition, setEdition] = useState(null);
  const [periode, setPeriode] = useState({ debut: aujourdhui(), fin: aujourdhui() });
  const [erreurs, setErreurs] = useState({});
  const { retour, envoi, executer } = useAction();

  function choisir(r) {
    setEdition(r.code);
    setF({
      code: r.code, disponible: r.disponible === 'true', nom: r.nom ?? '', telephone: r.telephone ?? '',
      immatriculation: r.immatriculation ?? '', capacite: r.capacite ?? '', typeMateriel: r.typeMateriel ?? 'FILET',
      quantiteStock: r.quantiteStock ?? '',
    });
    setErreurs({});
  }

  async function enregistrer(modifier) {
    const e = controler(type, f);
    setErreurs(e);
    if (Object.keys(e).length > 0) return;
    await executer(() => envoyer(modifier ? 'PUT' : 'POST', modifier ? `/ressources/${edition}` : '/ressources',
      TYPES[type], NS.ressources, document(type, f)), () => {
      etat.recharger();
      if (!modifier) setF(VIDE);
    });
  }

  async function indisponible() {
    if (!periode.debut || !periode.fin || periode.fin < periode.debut) {
      setErreurs({ periode: 'Période invalide' });
      return;
    }
    setErreurs({});
    await executer(() => envoyer('POST', `/ressources/${edition}/indisponibilites`, 'indisponibilite', NS.ressources, periode), etat.recharger);
  }

  return (
    <main className="carte large">
      <Titre ecran="E17">Gestion des ressources</Titre>
      <label className="choix-vue">Type
        <select value={type} onChange={(e) => { setType(e.target.value); setEdition(null); setF(VIDE); }}>
          {Object.keys(TYPES).map((t) => <option key={t} value={t}>{libelle(t)}</option>)}
        </select>
      </label>
      <Charge etat={etat}>
        {(ressources) => (
          <table>
            <thead><tr><th>Identifiant</th><th>Caractéristiques</th><th>Disponibilité</th></tr></thead>
            <tbody>
              {ressources.map((r) => (
                <tr key={r.code} className={edition === r.code ? 'choisi' : ''} onClick={() => choisir(r)}>
                  <td>{r.code}</td>
                  <td>{caracteristique(r)}</td>
                  <td>{r.disponible === 'true' ? 'Disponible' : 'Hors service'}
                    {[].concat(r.indisponibilite ?? []).map((p) => (
                      <span key={p.debut} className="discret"><br />indisponible du {dateFr(p.debut)} au {dateFr(p.fin)}</span>))}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </Charge>
      <section className="fiche">
        <h2>{edition ? `Ressource ${edition}` : 'Nouvelle ressource'}</h2>
        <div className="ligne-champs">
          <label>Identifiant / nom *
            <input value={f.code} disabled={Boolean(edition)} onChange={(e) => setF({ ...f, code: e.target.value })} />
            {erreurs.code && <span className="erreur-champ">{erreurs.code}</span>}
          </label>
          {type === 'OUVRIER' && (
            <>
              <label>Nom *<input value={f.nom} onChange={(e) => setF({ ...f, nom: e.target.value })} /></label>
              <label>Téléphone *<input type="tel" value={f.telephone} onChange={(e) => setF({ ...f, telephone: e.target.value })} /></label>
            </>
          )}
          {type === 'TRACTEUR' && <label>Immatriculation *<input value={f.immatriculation} onChange={(e) => setF({ ...f, immatriculation: e.target.value })} /></label>}
          {type === 'BENNE' && <label>Capacité (kg) *<input type="number" min="1" value={f.capacite} onChange={(e) => setF({ ...f, capacite: e.target.value })} /></label>}
          {type === 'MATERIEL' && (
            <>
              <label>Matériel
                <select value={f.typeMateriel} onChange={(e) => setF({ ...f, typeMateriel: e.target.value })}>
                  <option value="FILET">Filets</option><option value="VIBREUR">Vibreurs</option>
                </select>
              </label>
              <label>Stock<input type="number" min="0" value={f.quantiteStock} onChange={(e) => setF({ ...f, quantiteStock: e.target.value })} /></label>
            </>
          )}
          <label className="case"><input type="checkbox" checked={f.disponible} onChange={(e) => setF({ ...f, disponible: e.target.checked })} /> En service</label>
        </div>
        {erreurs.car && <span className="erreur-champ">{erreurs.car}</span>}
        <div className="actions">
          <button type="button" disabled={envoi || Boolean(edition)} onClick={() => enregistrer(false)}>Ajouter</button>
          <button type="button" disabled={envoi || !edition} onClick={() => enregistrer(true)}>Modifier</button>
          {edition && <button type="button" className="secondaire-plein" onClick={() => { setEdition(null); setF(VIDE); }}>Nouvelle</button>}
        </div>
        {edition && (
          <div className="ligne-champs">
            <label>Indisponible du<input type="date" value={periode.debut} onChange={(e) => setPeriode({ ...periode, debut: e.target.value })} /></label>
            <label>au<input type="date" value={periode.fin} onChange={(e) => setPeriode({ ...periode, fin: e.target.value })} /></label>
            <button type="button" className="danger" disabled={envoi} onClick={indisponible}>Déclarer indisponible</button>
            {erreurs.periode && <span className="erreur-champ">{erreurs.periode}</span>}
          </div>
        )}
        <Retour retour={retour} />
      </section>
    </main>
  );
}
