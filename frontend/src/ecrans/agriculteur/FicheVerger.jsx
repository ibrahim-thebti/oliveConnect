// E06 « Fiche verger » — UC04 Gérer ses vergers, UC25 Géolocaliser le verger.
// Réutilisée par l'application intranet (saisie pour le compte d'un agriculteur : champ idAgriculteur).
import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import CarteLeaflet from '../../composants/CarteLeaflet.jsx';
import { Retour, Titre, useAction, useReferentiels } from '../../composants/commun.jsx';
import { proposerPosition } from '../../composants/geolocalisation.js';
import { envoyer, lire } from '../../services/api.js';
import { NS, liste } from '../../services/xml.js';

const VIDE = { idAgriculteur: '', nom: '', superficie: '', latitude: '', longitude: '', variete: [], parcelle: [] };

/** Règles de la maquette E06 (le schéma XSD les contrôle aussi côté serveur). */
export function controlerVerger(v, intranet) {
  const e = {};
  if (intranet && !v.idAgriculteur.trim()) e.idAgriculteur = 'Champ obligatoire';
  if (!v.nom.trim()) e.nom = 'Champ obligatoire';
  if (v.superficie === '' || !(Number(v.superficie) > 0)) e.superficie = 'Superficie invalide';
  if (v.variete.length === 0) e.variete = 'Champ obligatoire';
  const lat = Number(v.latitude);
  const lon = Number(v.longitude);
  if (v.latitude === '' || v.longitude === '') e.position = 'Position GPS indisponible : placez le verger sur la carte';
  else if (Number.isNaN(lat) || Number.isNaN(lon) || Math.abs(lat) > 90 || Math.abs(lon) > 180) e.position = 'Coordonnées invalides';
  v.parcelle.forEach((p, i) => {
    if (!p.numero.trim() || !(Number(p.superficie) > 0) || !p.variete) e[`parcelle${i}`] = 'Parcelle incomplète';
  });
  return e;
}

export default function FicheVerger({ retourVers = '/agriculteur', intranet = false, agriculteurs = [] }) {
  const { id } = useParams();
  const nouveau = !id || id === 'nouveau';
  const naviguer = useNavigate();
  const { varietes } = useReferentiels();
  const [v, setV] = useState(VIDE);
  const [erreurs, setErreurs] = useState({});
  const [info, setInfo] = useState('');
  const [sansCarte, setSansCarte] = useState(false);
  const { retour, setRetour, envoi, executer } = useAction();

  useEffect(() => {
    if (nouveau) return;
    lire(`/vergers/${id}`).then((x) => setV({
      idAgriculteur: x.idAgriculteur ?? '',
      nom: x.nom,
      superficie: x.superficie,
      latitude: x.latitude,
      longitude: x.longitude,
      variete: liste(x.variete),
      parcelle: liste(x.parcelle),
    })).catch((e) => setRetour({ succes: false, message: e.message }));
  }, [id, nouveau, setRetour]);

  async function utiliserMaPosition() {
    setInfo('Recherche de la position…');
    try {
      const p = await proposerPosition(nouveau ? undefined : id);
      setV((x) => ({ ...x, latitude: Number(p.latitude).toFixed(6), longitude: Number(p.longitude).toFixed(6) }));
      setInfo(p.source === 'GPS'
        ? `Position GPS proposée${p.nomVerger ? ` (verger le plus proche : ${p.nomVerger})` : ''} : vous pouvez la corriger sur la carte.`
        : `Position GPS indisponible : position du verger « ${p.nomVerger} » proposée, placez le verger sur la carte.`);
    } catch (e) {
      setInfo(e.message);
    }
  }

  function basculerVariete(code) {
    setV((x) => ({ ...x, variete: x.variete.includes(code) ? x.variete.filter((c) => c !== code) : [...x.variete, code] }));
  }

  function parcelle(i, champ, valeur) {
    setV((x) => ({ ...x, parcelle: x.parcelle.map((p, j) => (j === i ? { ...p, [champ]: valeur } : p)) }));
  }

  async function enregistrer(ev) {
    ev.preventDefault();
    const e = controlerVerger(v, intranet);
    setErreurs(e);
    if (Object.keys(e).length > 0) return;
    const doc = {
      idAgriculteur: intranet ? v.idAgriculteur.trim() : undefined,
      nom: v.nom.trim(),
      superficie: v.superficie,
      latitude: v.latitude,
      longitude: v.longitude,
      variete: v.variete,
      parcelle: v.parcelle.map((p) => ({ numero: p.numero.trim(), superficie: p.superficie, variete: p.variete })),
    };
    const r = await executer(() => envoyer(nouveau ? 'POST' : 'PUT', nouveau ? '/vergers' : `/vergers/${id}`,
      'verger', NS.vergers, doc));
    if (r) setTimeout(() => naviguer(retourVers), 900);
  }

  const deplacer = (lat, lon) => setV((x) => ({ ...x, latitude: lat.toFixed(6), longitude: lon.toFixed(6) }));

  return (
    <main className="carte">
      <Titre ecran="E06">{nouveau ? 'Nouveau verger' : 'Fiche verger'}</Titre>
      <form onSubmit={enregistrer} noValidate>
        {intranet && (
          <label>Agriculteur *
            {agriculteurs.length > 0 ? (
              <select value={v.idAgriculteur} onChange={(e) => setV({ ...v, idAgriculteur: e.target.value })}
                      disabled={!nouveau}>
                <option value="">Choisir…</option>
                {agriculteurs.map((a) => <option key={a.id} value={a.id}>{a.prenom} {a.nom} ({a.login})</option>)}
              </select>
            ) : (
              <input value={v.idAgriculteur} onChange={(e) => setV({ ...v, idAgriculteur: e.target.value })}
                     placeholder="Identifiant du compte (ex. u-agri01)" disabled={!nouveau} />
            )}
            {erreurs.idAgriculteur && <span className="erreur-champ">{erreurs.idAgriculteur}</span>}
          </label>
        )}
        <label>Nom du verger *
          <input value={v.nom} onChange={(e) => setV({ ...v, nom: e.target.value })} />
          {erreurs.nom && <span className="erreur-champ">{erreurs.nom}</span>}
        </label>
        <label>Superficie (ha) *
          <input type="number" min="0" step="0.01" value={v.superficie}
                 onChange={(e) => setV({ ...v, superficie: e.target.value })} />
          {erreurs.superficie && <span className="erreur-champ">{erreurs.superficie}</span>}
        </label>
        <fieldset>
          <legend>Variété(s) d'olives *</legend>
          <div className="cases">
            {varietes.map((x) => (
              <label key={x.code} className="case">
                <input type="checkbox" checked={v.variete.includes(x.code)} onChange={() => basculerVariete(x.code)} />
                {x.libelle}
              </label>
            ))}
          </div>
          {erreurs.variete && <span className="erreur-champ">{erreurs.variete}</span>}
        </fieldset>
        <fieldset>
          <legend>Parcelles</legend>
          {v.parcelle.map((p, i) => (
            // eslint-disable-next-line react/no-array-index-key
            <div className="ligne-parcelle" key={i}>
              <input aria-label="Numéro" placeholder="N°" value={p.numero} onChange={(e) => parcelle(i, 'numero', e.target.value)} />
              <input aria-label="Superficie (ha)" placeholder="ha" type="number" min="0" step="0.01" value={p.superficie}
                     onChange={(e) => parcelle(i, 'superficie', e.target.value)} />
              <select aria-label="Variété" value={p.variete} onChange={(e) => parcelle(i, 'variete', e.target.value)}>
                <option value="">Variété…</option>
                {varietes.map((x) => <option key={x.code} value={x.code}>{x.libelle}</option>)}
              </select>
              <button type="button" className="petit danger" onClick={() => setV({ ...v, parcelle: v.parcelle.filter((_, j) => j !== i) })}>Retirer</button>
              {erreurs[`parcelle${i}`] && <span className="erreur-champ">{erreurs[`parcelle${i}`]}</span>}
            </div>
          ))}
          <button type="button" className="petit" onClick={() => setV({ ...v, parcelle: [...v.parcelle, { numero: '', superficie: '', variete: '' }] })}>
            Ajouter une parcelle
          </button>
        </fieldset>
        <fieldset>
          <legend>Position *</legend>
          {!sansCarte && (
            <CarteLeaflet hauteur={280} repere={{ latitude: v.latitude, longitude: v.longitude }}
                          onDeplacer={deplacer} onIndisponible={() => setSansCarte(true)} />
          )}
          <p className="discret">{sansCarte ? 'Carte indisponible : saisissez les coordonnées.' : 'Touchez la carte ou déplacez le repère pour corriger la position.'}</p>
          <div className="ligne-champs">
            <label>Latitude
              <input value={v.latitude} onChange={(e) => setV({ ...v, latitude: e.target.value })} inputMode="decimal" />
            </label>
            <label>Longitude
              <input value={v.longitude} onChange={(e) => setV({ ...v, longitude: e.target.value })} inputMode="decimal" />
            </label>
          </div>
          <button type="button" className="petit" onClick={utiliserMaPosition}>Utiliser ma position</button>
          {info && <p className="info">{info}</p>}
          {erreurs.position && <span className="erreur-champ">{erreurs.position}</span>}
        </fieldset>
        <Retour retour={retour} />
        <div className="actions">
          <button type="submit" disabled={envoi}>Enregistrer</button>
          <button type="button" className="secondaire-plein" onClick={() => naviguer(retourVers)}>Annuler</button>
        </div>
      </form>
    </main>
  );
}
