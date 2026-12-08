// Client de l'interface IApiRest (composant « Services REST » de la 3.2).
import { NS, creerXml, elements, lireXml, racine, texte } from './xml.js';

export class ErreurApi extends Error {
  constructor(statut, message, details = []) {
    super(message);
    this.statut = statut;
    this.details = details;
  }
}

/** Appel REST : corps et réponse en XML ; la session est portée par le cookie (même origine). */
export async function appeler(methode, chemin, corpsXml) {
  let reponse;
  try {
    reponse = await fetch(`/api${chemin}`, {
      method: methode,
      credentials: 'same-origin',
      headers: {
        Accept: 'application/xml',
        ...(corpsXml ? { 'Content-Type': 'application/xml' } : {}),
      },
      body: corpsXml,
    });
  } catch {
    throw new ErreurApi(0, 'Serveur injoignable');
  }
  const contenu = await reponse.text();
  let doc = null;
  try {
    doc = contenu ? lireXml(contenu) : null;
  } catch {
    if (reponse.ok) throw new ErreurApi(reponse.status, 'Réponse illisible');
  }
  if (!reponse.ok) {
    const message = texte(doc, NS.commun, 'message') || `Erreur ${reponse.status}`;
    const details = elements(doc, NS.commun, 'detail').map((d) => d.textContent);
    throw new ErreurApi(reponse.status, message, details);
  }
  return doc;
}

/** GET -> objet de l'élément racine. */
export async function lire(chemin) {
  return racine(await appeler('GET', chemin));
}

/** Envoi d'un document construit depuis un objet ; renvoie l'objet de la réponse (souvent &lt;confirmation&gt;). */
export async function envoyer(methode, chemin, nomRacine, ns, champs) {
  const corps = nomRacine ? creerXml(nomRacine, ns, champs) : undefined;
  return racine(await appeler(methode, chemin, corps));
}

/** Corps &lt;motif&gt; (refus, rejet, décision, observation). */
export function motif(texteSaisi) {
  return creerXml('motif', NS.commun, texteSaisi ?? '');
}

/** Paramètres d'URL sans les valeurs vides. */
export function requete(params) {
  const p = new URLSearchParams();
  for (const [k, v] of Object.entries(params)) {
    if (v !== undefined && v !== null && v !== '' && v !== false) p.set(k, v);
  }
  const s = p.toString();
  return s ? `?${s}` : '';
}
