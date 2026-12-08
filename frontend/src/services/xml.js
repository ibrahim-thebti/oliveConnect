// Échanges XML côté client : les services REST n'échangent que des documents XML (Partie 3 §1).
// Construction par l'API DOM (jamais par concaténation de texte) : les saisies sont toujours échappées.

const BASE = 'http://oliveconnect.tn/';

/** Espaces de noms des schémas de xml/schemas (un par paquetage de la 2.4). */
export const NS = {
  commun: `${BASE}commun`,
  comptes: `${BASE}comptes`,
  vergers: `${BASE}vergers`,
  alertes: `${BASE}alertes`,
  collectes: `${BASE}collectes`,
  ressources: `${BASE}ressources`,
  pressoirs: `${BASE}pressoirs`,
  echanges: `${BASE}echanges`,
  suivi: `${BASE}suivi`,
};

/** Texte XML -> Document ; lève une erreur si le document est mal formé. */
export function lireXml(texte) {
  const doc = new DOMParser().parseFromString(texte, 'application/xml');
  if (doc.getElementsByTagName('parsererror').length > 0) {
    throw new Error('Document XML mal formé');
  }
  return doc;
}

/**
 * Construit un document : creerXml('demandeConnexion', NS.comptes, { identifiant: 'a', motDePasse: 'b' }).
 * Les valeurs objet produisent des sous-éléments ; les tableaux, des éléments répétés ; undefined, null et ''
 * sont omis (éléments facultatifs). L'ordre des clés doit suivre la séquence du schéma XSD.
 */
export function creerXml(racine, ns, champs) {
  const doc = document.implementation.createDocument(ns, racine, null);
  if (typeof champs === 'object' && champs !== null) ajouter(doc, doc.documentElement, ns, champs);
  else if (champs !== undefined && champs !== null) doc.documentElement.textContent = String(champs);
  return new XMLSerializer().serializeToString(doc);
}

function ajouter(doc, parent, ns, champs) {
  for (const [nom, valeur] of Object.entries(champs)) {
    for (const v of Array.isArray(valeur) ? valeur : [valeur]) {
      if (v === undefined || v === null || v === '') continue;
      const e = doc.createElementNS(ns, nom);
      if (typeof v === 'object') ajouter(doc, e, ns, v);
      else e.textContent = String(v);
      parent.appendChild(e);
    }
  }
}

/** Texte du premier élément {ns}nom sous noeud (ou chaîne vide). */
export function texte(noeud, ns, nom) {
  const e = noeud?.getElementsByTagNameNS(ns, nom)[0];
  return e ? e.textContent : '';
}

/** Tous les éléments {ns}nom sous noeud. */
export function elements(noeud, ns, nom) {
  return noeud ? Array.from(noeud.getElementsByTagNameNS(ns, nom)) : [];
}

/**
 * Élément XML -> objet JavaScript (noms locaux) : un élément feuille donne son texte, un élément composé un
 * objet ; un nom répété donne un tableau. Utiliser liste() pour lire un élément « 0..* ».
 */
export function objet(element) {
  if (!element) return {};
  const enfants = Array.from(element.children);
  if (enfants.length === 0) return element.textContent;
  const o = {};
  for (const e of enfants) {
    const v = objet(e);
    const nom = e.localName;
    if (nom in o) o[nom] = Array.isArray(o[nom]) ? [...o[nom], v] : [o[nom], v];
    else o[nom] = v;
  }
  return o;
}

/** Document -> objet de son élément racine. */
export function racine(doc) {
  return doc ? objet(doc.documentElement) : {};
}

/** Valeur « 0..* » -> tableau (absente ou vide -> []). */
export function liste(v) {
  if (v === undefined || v === null || v === '') return [];
  return Array.isArray(v) ? v : [v];
}

/** Choix UneRessource (ouvrier | tracteur | benne | materiel) -> tableau d'objets avec leur type. */
export const TYPES_RESSOURCE = { ouvrier: 'OUVRIER', tracteur: 'TRACTEUR', benne: 'BENNE', materiel: 'MATERIEL' };
export function ressourcesDe(o) {
  if (!o || typeof o !== 'object') return [];
  return Object.keys(TYPES_RESSOURCE)
    .flatMap((t) => liste(o[t]).map((r) => ({
      ...r,
      // L'élément « type » du matériel (FILET, VIBREUR) devient typeMateriel
      typeMateriel: t === 'materiel' ? r.type : undefined,
      element: t,
      type: TYPES_RESSOURCE[t],
    })))
    .sort((a, b) => a.code.localeCompare(b.code));
}
