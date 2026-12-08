// Composants partagés par les écrans (conventions communes des maquettes 1.4, §I.7) :
// aide contextuelle « ? », messages sous le formulaire, chargement des données, libellés.
import { useCallback, useEffect, useRef, useState } from 'react';
import { lire } from '../services/api.js';
import { liste } from '../services/xml.js';
import Icone from './icones.jsx';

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
    <div className={`alerte-msg ${retour.succes ? 'succes' : 'erreur'}`} role={retour.succes ? 'status' : 'alert'}>
      <Icone nom={retour.succes ? 'succes' : 'erreur'} taille={20} />
      <div>
        <p>{retour.message}</p>
        {retour.details?.length > 0 && <ul>{retour.details.map((d) => <li key={d}>{d}</li>)}</ul>}
      </div>
    </div>
  );
}

/** Squelette de chargement : quelques lignes grises à la place du contenu. */
export function Squelette({ lignes = 4 }) {
  return (
    <div className="squelette" aria-busy="true" aria-live="polite">
      <span className="sr-only">Chargement…</span>
      {Array.from({ length: lignes }, (_, i) => <span key={i} className="squelette-ligne" style={{ width: `${92 - (i % 3) * 14}%` }} />)}
    </div>
  );
}

/** Zone de chargement : squelette, erreur de chargement (avec « Réessayer ») ou contenu. */
export function Charge({ etat, children, lignes }) {
  if (etat.chargement && !etat.donnees) return <Squelette lignes={lignes} />;
  if (etat.erreur) {
    return (
      <div className="etat-erreur">
        <Retour retour={{ succes: false, message: etat.erreur.message, details: etat.erreur.details }} />
        {etat.recharger && <button type="button" className="secondaire-plein petit" onClick={etat.recharger}>Réessayer</button>}
      </div>
    );
  }
  return children(etat.donnees);
}

/** État vide : icône, message et action pour en sortir. */
export function EtatVide({ icone = 'feuille', titre, children, action }) {
  return (
    <div className="etat-vide">
      <span className="etat-vide-icone"><Icone nom={icone} taille={26} /></span>
      <p className="etat-vide-titre">{titre}</p>
      {children && <p className="discret">{children}</p>}
      {action}
    </div>
  );
}

const TONS = {
  TERMINEE: 'succes', VALIDEE: 'succes', TRAITEE: 'succes', ACCEPTEE: 'succes', LIVRE: 'succes', MATURITE_OPTIMALE: 'succes',
  PLANIFIEE: 'info', EN_COURS: 'info', PRISE_EN_CHARGE: 'info', PREVU: 'info',
  EN_ATTENTE_VALIDATION: 'avert', EN_ATTENTE: 'avert', NOUVELLE: 'avert', PLUIE: 'avert',
  URGENTE: 'danger', REFUSEE: 'danger', REJETEE: 'danger', RAVAGEURS: 'danger',
};

/** Pastille de statut (récolte, tournée, alerte, demande…) colorée selon son sens. */
export function Statut({ code, children }) {
  if (!code) return <span className="discret">—</span>;
  return <span className={`statut ${TONS[code] ?? 'neutre'}`}>{children ?? libelle(code)}</span>;
}

/** Compte de 0 à la valeur quand le chiffre apparaît (sauf si l'utilisateur réduit les animations). */
export function useCompteur(valeur, duree = 900) {
  const cible = Number(valeur);
  const [v, setV] = useState(Number.isFinite(cible) ? 0 : valeur);
  const premier = useRef(true);
  useEffect(() => {
    if (!Number.isFinite(cible)) { setV(valeur); return undefined; }
    const reduit = typeof window.matchMedia === 'function' && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (reduit || !premier.current) { setV(cible); return undefined; }
    premier.current = false;
    let image;
    const debut = performance.now();
    const pas = (t) => {
      const p = Math.min(1, (t - debut) / duree);
      setV(Math.round(cible * (1 - (1 - p) ** 3)));
      if (p < 1) image = requestAnimationFrame(pas);
    };
    image = requestAnimationFrame(pas);
    return () => cancelAnimationFrame(image);
  }, [cible, valeur, duree]);
  return v;
}

/** Indicateur chiffré : icône, valeur, libellé ; `unite` est ajoutée après la valeur. */
export function Chiffre({ icone, valeur, unite, libelle: texte, anime = false }) {
  const compte = useCompteur(anime ? valeur : NaN);
  const affiche = anime && Number.isFinite(Number(valeur)) ? compte : valeur;
  const nombre = typeof affiche === 'number' ? affiche.toLocaleString('fr-FR') : affiche;
  return (
    <div className="chiffre">
      {icone && <span className="chiffre-icone"><Icone nom={icone} taille={20} /></span>}
      <div>
        <p className="chiffre-valeur">{nombre ?? '—'}{unite && <span className="chiffre-unite"> {unite}</span>}</p>
        <p className="chiffre-libelle">{texte}</p>
      </div>
    </div>
  );
}

/** Barre de progression lisible (pourcentage). */
export function Progression({ valeur, libelle: texte }) {
  const n = Math.max(0, Math.min(100, Number(valeur) || 0));
  return (
    <span className="progression">
      <span className="progression-piste" role="progressbar" aria-valuemin={0} aria-valuemax={100} aria-valuenow={n}
            aria-label={texte ?? 'Avancement'}>
        <span className="progression-barre" style={{ width: `${n}%` }} />
      </span>
      <span className="progression-valeur">{n} %</span>
    </span>
  );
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
  const zone = useRef(null);
  useEffect(() => {
    if (!ouverte) return undefined;
    const fermer = (e) => { if (e.key === 'Escape' || (e.type === 'mousedown' && !zone.current?.contains(e.target))) setOuverte(false); };
    document.addEventListener('keydown', fermer);
    document.addEventListener('mousedown', fermer);
    return () => { document.removeEventListener('keydown', fermer); document.removeEventListener('mousedown', fermer); };
  }, [ouverte]);
  return (
    <span className="aide" ref={zone}>
      <button type="button" className="bouton-aide" aria-expanded={ouverte}
              aria-label={`Aide de l'écran ${ecran}`} title="Aide" onClick={() => setOuverte(!ouverte)}>
        <Icone nom="aide" taille={18} />
      </button>
      {ouverte && (
        <span className="bulle-aide" role="note">
          <strong>{r?.titre ?? ecran}</strong>
          <span>{r?.texte ?? 'Aide non disponible.'}</span>
        </span>
      )}
    </span>
  );
}

/** En-tête d'écran : titre, aide, phrase d'explication facultative et actions à droite. */
export function Titre({ ecran, children, sousTitre, actions }) {
  return (
    <header className="entete-page">
      <div className="entete-page-texte">
        <div className="titre-ecran">
          <h1>{children}</h1>
          <Aide ecran={ecran} />
        </div>
        {sousTitre && <p className="entete-page-sous-titre">{sousTitre}</p>}
      </div>
      {actions && <div className="entete-page-actions">{actions}</div>}
    </header>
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
  if (niveau === undefined || niveau === null || niveau === '') return '#a3a796';
  const n = Number(niveau);
  if (n >= seuil) return '#34431a';
  if (n >= seuil - 20) return '#7a8f3a';
  return '#c6d69a';
}

export function Pastille({ niveau, seuil }) {
  return (
    <span className="pastille" style={{ background: couleurMaturite(niveau, seuil) }}
          title={niveau === '' || niveau === undefined ? 'Maturité inconnue' : `Maturité ${niveau} %`} />
  );
}
