// E09 « Signaler une alerte » — UC07 Signaler une alerte verger, UC25 Géolocaliser le verger.
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Charge, Retour, Titre, libelle, useAction, useDonnees } from '../../composants/commun.jsx';
import { proposerPosition } from '../../composants/geolocalisation.js';
import { envoyer, lire } from '../../services/api.js';
import { NS, liste } from '../../services/xml.js';

const TYPES = ['MATURITE_OPTIMALE', 'PLUIE', 'RAVAGEURS', 'AUTRE'];

export default function SignalerAlerte() {
  const naviguer = useNavigate();
  const etat = useDonnees(() => lire('/vergers').then((v) => liste(v.verger)));
  const [s, setS] = useState({ idVerger: '', type: 'MATURITE_OPTIMALE', description: '', latitude: '', longitude: '' });
  const [source, setSource] = useState('');
  const [erreurs, setErreurs] = useState({});
  const { retour, envoi, executer } = useAction();

  function choisirVerger(id, vergers) {
    const v = vergers.find((x) => x.id === id);
    setS((x) => ({ ...x, idVerger: id, latitude: v?.latitude ?? '', longitude: v?.longitude ?? '' }));
    setSource(v ? 'Position du verger' : '');
  }

  async function utiliserMaPosition() {
    try {
      const p = await proposerPosition(s.idVerger || undefined);
      setS((x) => ({ ...x, latitude: Number(p.latitude).toFixed(6), longitude: Number(p.longitude).toFixed(6) }));
      setSource(p.source === 'GPS' ? 'GPS' : 'Position GPS indisponible : position du verger');
    } catch (e) {
      setSource(e.message);
    }
  }

  async function signaler(ev) {
    ev.preventDefault();
    const e = {};
    if (!s.idVerger) e.idVerger = 'Champ obligatoire';
    if (s.type === 'AUTRE' && !s.description.trim()) e.description = 'Description obligatoire pour le type « Autre »';
    if (s.latitude === '' || s.longitude === '') e.position = 'Position obligatoire';
    setErreurs(e);
    if (Object.keys(e).length > 0) return;
    const r = await executer(() => envoyer('POST', '/alertes', 'signalementAlerte', NS.alertes, {
      idVerger: s.idVerger, type: s.type, description: s.description.trim(), latitude: s.latitude, longitude: s.longitude,
    }));
    if (r) setTimeout(() => naviguer('/agriculteur/suivi?vue=alertes'), 1200);
  }

  return (
    <main className="carte">
      <Titre ecran="E09">Signaler une alerte</Titre>
      <Charge etat={etat}>
        {(vergers) => (
          <form onSubmit={signaler} noValidate>
            <label>Verger *
              <select value={s.idVerger} onChange={(e) => choisirVerger(e.target.value, vergers)}>
                <option value="">Choisir…</option>
                {vergers.map((v) => <option key={v.id} value={v.id}>{v.nom}</option>)}
              </select>
              {erreurs.idVerger && <span className="erreur-champ">{erreurs.idVerger}</span>}
            </label>
            <fieldset className="radios">
              <legend>Type d'alerte *</legend>
              {TYPES.map((t) => (
                <label key={t} className="case">
                  <input type="radio" name="type" checked={s.type === t} onChange={() => setS({ ...s, type: t })} /> {libelle(t)}
                </label>
              ))}
            </fieldset>
            <label>Description {s.type === 'AUTRE' ? '*' : '(obligatoire si Autre)'}
              <textarea rows="3" value={s.description} onChange={(e) => setS({ ...s, description: e.target.value })} />
              {erreurs.description && <span className="erreur-champ">{erreurs.description}</span>}
            </label>
            <p className="discret">
              Position proposée : {s.latitude ? `${Number(s.latitude).toFixed(5)}, ${Number(s.longitude).toFixed(5)}` : '—'}
              {source && ` (${source})`}
            </p>
            {erreurs.position && <span className="erreur-champ">{erreurs.position}</span>}
            <Retour retour={retour} />
            <div className="actions">
              <button type="button" className="secondaire-plein" onClick={utiliserMaPosition}>Utiliser ma position</button>
              <button type="submit" disabled={envoi}>Envoyer le signalement</button>
            </div>
          </form>
        )}
      </Charge>
    </main>
  );
}
