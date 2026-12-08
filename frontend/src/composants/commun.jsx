// Composants partagés par les écrans (conventions communes des maquettes 1.4, §I.7) :
// aide contextuelle « ? », messages sous le formulaire, chargement des données, libellés.
import { useCallback, useEffect, useState } from 'react';
import { lire } from '../services/api.js';
import { liste } from '../services/xml.js';

// ------------------------------------------------------------------------------------------ données

/** Charge des données ; recharger() relance le chargement (après une action). */
export function useDonnees(chargeur, dependances = []) {
  const [etat, setEtat] = useState({ donnees: null, erreur: null, chargement: true });
  const [version, setVersion] = useState(0);
  useEffect(() => {
    let actif = true;
    setEtat((e) => ({ ...e, chargement: true }));
    chargeur()
      .then((donnees) => actif && setEtat({ donnees, erreur: null, chargement: false }))
      .catch((erreur) => actif && setEtat({ donnees: null, erreur, chargement: false }));
    return () => { actif = false; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...dependances, version]);
  const recharger = useCallback(() => setVersion((v) => v + 1), []);
  return { ...etat, recharger };
}

/** Exécute une action et garde son résultat (confirmation ou erreur) pour l'afficher. */
export function useAction() {
  const [retour, setRetour] = useState(null);
  const [envoi, setEnvoi] = useState(false);
  const executer = useCallback(async (action, apres) => {
    setEnvoi(true);
    setRetour(null);
    try {
      const r = await action();
      const message = typeof r === 'string' ? r : r?.message;
      const details = liste(r?.detail);
      setRetour(message ? { succes: true, message, details } : null);
      if (apres) await apres(r);
      return r;
    } catch (e) {
      setRetour({ succes: false, message: e.message, details: e.details ?? [] });
      return undefined;
    } finally {
      setEnvoi(false);
    }
  }, []);
  return { retour, setRetour, envoi, executer };
}

/** Message de confirmation ou d'erreur des maquettes, avec ses détails (alternatives, erreurs XSD…). */
export function Retour({ retour }) {
  if (!retour) return null;
  return (
    <div className={retour.succes ? 'succes' : 'erreur'} role={retour.succes ? 'status' : 'alert'}>
      <p>{retour.message}</p>
      {retour.details?.length > 0 && <ul>{retour.details.map((d) => <li key={d}>{d}</li>)}</ul>}
    </div>
  );
}

/** Zone de chargement : affiche l'erreur de chargement ou le contenu. */
export function Charge({ etat, children }) {
  if (etat.chargement && !etat.donnees) return <p className="discret">Chargement…</p>;
  if (etat.erreur) return <Retour retour={{ succes: false, message: etat.erreur.message, details: etat.erreur.details }} />;
  return children(etat.donnees);
}

// ---------------------------------------------------------------------------------------------- aide

let accueilEnCache = null;
/** Informations publiques (UC02) : listes de référence et rubriques d'aide, chargées une fois. */
export function accueil() {
  if (!accueilEnCache) {
    accueilEnCache = lire('/public/accueil').catch((e) => {
      accueilEnCache = null;
      throw e;
    });
  }
  return accueilEnCache;
}
export function oublierAccueil() {
  accueilEnCache = null;
}

/** Référentiels (variétés, types d'alerte, classes de qualité) pour les listes déroulantes. */
export function useReferentiels() {
  const [r, setR] = useState({ varietes: [], typesAlerte: [], classes: [], seuil: 70, rubriques: [] });
  useEffect(() => {
    accueil().then((a) => setR({
      varietes: liste(a.variete),
      typesAlerte: liste(a.typeAlerte),
      classes: liste(a.classeQualite),
      seuil: Number(a.seuilMaturite),
      rubriques: liste(a.rubrique),
    })).catch(() => {});
  }, []);
  return r;
}

/** Icône « ? » d'aide contextuelle présente sur chaque écran (§I.7). */
export function Aide({ ecran }) {
  const [ouverte, setOuverte] = useState(false);
  const { rubriques } = useReferentiels();
  const r = rubriques.find((x) => x.ecran === ecran);
  return (
    <span className="aide">
      <button type="button" className="bouton-aide" aria-expanded={ouverte}
              aria-label={`Aide de l'écran ${ecran}`} onClick={() => setOuverte(!ouverte)}>?</button>
      {ouverte && (
        <span className="bulle-aide" role="note">
          <strong>{r?.titre ?? ecran}</strong>
          <span>{r?.texte ?? 'Aide non disponible.'}</span>
        </span>
      )}
    </span>
  );
}

/** Titre d'écran avec son aide. */
export function Titre({ ecran, children }) {
  return (
    <div className="titre-ecran">
      <h1>{children}</h1>
      <Aide ecran={ecran} />
    </div>
  );
}

// ------------------------------------------------------------------------------------------ formats

export function dateFr(iso) {
  if (!iso) return '';
  const [a, m, j] = iso.slice(0, 10).split('-');
  return `${j}/${m}/${a}`;
}

export function dateHeureFr(iso) {
  if (!iso) return '';
  return `${dateFr(iso)} ${iso.slice(11, 16)}`;
}

export function kg(v) {
  if (v === undefined || v === null || v === '') return '—';
  return `${Number(v).toLocaleString('fr-FR')} kg`;
}

export function aujourdhui() {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

export function plusJours(iso, n) {
  const d = new Date(`${iso}T12:00:00`);
  d.setDate(d.getDate() + n);
  return d.toISOString().slice(0, 10);
}

export const LIBELLES = {
  PLANIFIEE: 'Planifiée',
  URGENTE: 'Urgente',
  EN_COURS: 'En cours',
  TERMINEE: 'Terminée',
  EN_ATTENTE_VALIDATION: 'En attente de validation',
  VALIDEE: 'Validée',
  REFUSEE: 'Refusée',
  ANNULEE: 'Annulée',
  NOUVELLE: 'Nouvelle',
  PRISE_EN_CHARGE: 'Prise en charge',
  TRAITEE: 'Traitée',
  REJETEE: 'Rejetée',
  MATURITE_OPTIMALE: 'Maturité optimale',
  PLUIE: 'Pluie',
  RAVAGEURS: 'Ravageurs',
  AUTRE: 'Autre',
  AGRICULTEUR: 'Agriculteur',
  RESPONSABLE_COLLECTE: 'Responsable de collecte',
  CHEF_EQUIPE: "Chef d'équipe",
  RESPONSABLE_LOGISTIQUE: 'Responsable logistique',
  RESPONSABLE_PRESSOIR: 'Responsable du pressoir',
  ADMINISTRATEUR: 'Administrateur',
  EN_ATTENTE: 'En attente',
  ACCEPTEE: 'Acceptée',
  OUVRIER: 'Ouvriers',
  TRACTEUR: 'Tracteurs',
  BENNE: 'Bennes',
  MATERIEL: 'Matériel',
  FILET: 'Filets',
  VIBREUR: 'Vibreurs',
  PREVU: 'Prévu',
  LIVRE: 'Reçu',
};

export function libelle(code) {
  return LIBELLES[code] ?? code ?? '';
}

/** Couleur de maturité (carte et listes) : vert pâle -> olive foncé ; seuil paramétré mis en évidence. */
export function couleurMaturite(niveau, seuil = 70) {
  if (niveau === undefined || niveau === null || niveau === '') return '#9aa08c';
  const n = Number(niveau);
  if (n >= seuil) return '#3d4f1f';
  if (n >= seuil - 20) return '#7a8f3a';
  return '#c3d69b';
}

export function Pastille({ niveau, seuil }) {
  return (
    <span className="pastille" style={{ background: couleurMaturite(niveau, seuil) }}
          title={niveau === '' || niveau === undefined ? 'Maturité inconnue' : `Maturité ${niveau} %`} />
  );
}
