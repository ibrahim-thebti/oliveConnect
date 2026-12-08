// Session de l'utilisateur connecté (UC24) partagée par tous les écrans.
import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { appeler, ErreurApi } from './api.js';
import { NS, creerXml, texte } from './xml.js';

const ContexteSession = createContext(null);

/** Espace d'accueil de chaque profil (navigation de l'écran E04, étape 1.4). */
export const ESPACE_PAR_PROFIL = {
  AGRICULTEUR: '/agriculteur',
  RESPONSABLE_COLLECTE: '/collecte/demandes',
  CHEF_EQUIPE: '/collecte/terrain',
  RESPONSABLE_LOGISTIQUE: '/logistique',
  RESPONSABLE_PRESSOIR: '/pressoir',
  ADMINISTRATEUR: '/administration',
};

function lireCompte(doc) {
  const c = doc.getElementsByTagNameNS(NS.comptes, 'compte')[0];
  return {
    id: texte(c, NS.comptes, 'id'),
    nom: texte(c, NS.comptes, 'nom'),
    prenom: texte(c, NS.comptes, 'prenom'),
    login: texte(c, NS.comptes, 'login'),
    profil: texte(c, NS.comptes, 'profil'),
  };
}

export function FournisseurSession({ children }) {
  const [compte, setCompte] = useState(null);
  const [chargement, setChargement] = useState(true);

  useEffect(() => {
    appeler('GET', '/sessions/courante')
      .then((doc) => setCompte(lireCompte(doc)))
      .catch((e) => {
        if (!(e instanceof ErreurApi) || e.statut !== 401) console.warn(e);
      })
      .finally(() => setChargement(false));
  }, []);

  const seConnecter = useCallback(async (identifiant, motDePasse) => {
    const doc = await appeler('POST', '/sessions',
      creerXml('demandeConnexion', NS.comptes, { identifiant, motDePasse }));
    const c = lireCompte(doc);
    setCompte(c);
    return c;
  }, []);

  const seDeconnecter = useCallback(async () => {
    await appeler('DELETE', '/sessions/courante');
    setCompte(null);
  }, []);

  return (
    <ContexteSession.Provider value={{ compte, chargement, seConnecter, seDeconnecter }}>
      {children}
    </ContexteSession.Provider>
  );
}

export function useSession() {
  return useContext(ContexteSession);
}
