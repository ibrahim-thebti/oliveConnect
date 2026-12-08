// Espaces de l'Application web (parties du composant « Application web », étape 3.2) : menu propre à chaque
// profil (§I.7) et écrans des maquettes 1.4. La navigation suit la carte de navigation de la 1.4.
import { useCallback, useEffect, useState } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import Coquille from '../composants/Coquille.jsx';
import { lire } from '../services/api.js';
import { useSession } from '../services/session.jsx';
import { liste } from '../services/xml.js';
import Notifications from './Notifications.jsx';
import CarteVergers from './public/CarteVergers.jsx';
import CollectePrevue from './agriculteur/CollectePrevue.jsx';
import DeclarerRecolte from './agriculteur/DeclarerRecolte.jsx';
import FicheVerger from './agriculteur/FicheVerger.jsx';
import MesVergers from './agriculteur/MesVergers.jsx';
import SignalerAlerte from './agriculteur/SignalerAlerte.jsx';
import Suivi from './agriculteur/Suivi.jsx';
import AlertesATraiter from './collecte/AlertesATraiter.jsx';
import Demandes from './collecte/Demandes.jsx';
import Planification from './collecte/Planification.jsx';
import TableauBord from './collecte/TableauBord.jsx';
import Terrain from './collecte/Terrain.jsx';
import Affectations from './logistique/Affectations.jsx';
import Approvisionnements from './logistique/Approvisionnements.jsx';
import Calendrier from './logistique/Calendrier.jsx';
import Ressources from './logistique/Ressources.jsx';
import Capacite from './pressoir/Capacite.jsx';
import Reception from './pressoir/Reception.jsx';
import Comptes from './administration/Comptes.jsx';
import Echanges from './administration/Echanges.jsx';
import Parametres from './administration/Parametres.jsx';

const RCO = ['RESPONSABLE_COLLECTE'];
const CHEF = ['CHEF_EQUIPE'];

/** menu : [chemin, libellé, profils (facultatif), icône] ; ecrans : [chemin, élément, profils (facultatif)]. */
export const ESPACES = {
  agriculteur: {
    titre: 'Espace agriculteur',
    profils: ['AGRICULTEUR'],
    menu: [['', 'Mes vergers', null, 'verger'], ['recolte', 'Déclarer une récolte', null, 'panier'], ['collectes', 'Collecte prévue', null, 'camion'],
      ['suivi', 'Suivi', null, 'suivi'], ['alerte', 'Signaler une alerte', null, 'alerte']],
    ecrans: [
      ['', <MesVergers />], ['vergers/:id', <FicheVerger />], ['recolte', <DeclarerRecolte />],
      ['collectes', <CollectePrevue />], ['alerte', <SignalerAlerte />], ['suivi', <Suivi />],
    ],
  },
  collecte: {
    titre: 'Espace collecte et terrain',
    profils: ['RESPONSABLE_COLLECTE', 'CHEF_EQUIPE'],
    menu: [['tableau-bord', 'Tableau de bord', RCO, 'graphique'], ['demandes', 'Demandes', RCO, 'boite'],
      ['tournees', 'Tournées', RCO, 'itineraire'], ['alertes', 'Alertes', RCO, 'alerte'], ['carte', 'Carte des vergers', RCO, 'carte'],
      ['terrain', 'Tournée du jour', CHEF, 'itineraire']],
    ecrans: [
      ['', null], ['demandes', <Demandes />, RCO], ['tournees', <Planification />, RCO], ['alertes', <AlertesATraiter />, RCO],
      ['carte', <CarteVergers />, RCO], ['tableau-bord', <TableauBord />, RCO],
      ['calendrier', <Calendrier retourPlanification="/collecte/tournees" />, RCO],
      ['affectations', <Affectations calendrier="/collecte/calendrier" />, RCO],
      ['terrain', <Terrain />, CHEF],
    ],
  },
  logistique: {
    titre: 'Espace logistique',
    profils: ['RESPONSABLE_LOGISTIQUE'],
    menu: [['', 'Ressources', null, 'personnes'], ['affectations', 'Affectations', null, 'presse'], ['calendrier', 'Calendrier', null, 'calendrier'],
      ['approvisionnements', 'Approvisionnements', null, 'colis']],
    ecrans: [
      ['', <Ressources />], ['affectations', <Affectations />], ['calendrier', <Calendrier />], ['approvisionnements', <Approvisionnements />],
    ],
  },
  pressoir: {
    titre: 'Espace pressoir',
    profils: ['RESPONSABLE_PRESSOIR'],
    menu: [['', 'Réceptions', null, 'goutte'], ['capacite', 'Capacité', null, 'jauge']],
    ecrans: [['', <Reception />], ['capacite', <Capacite />]],
  },
  administration: {
    titre: "Console d'administration",
    profils: ['ADMINISTRATEUR'],
    menu: [['', 'Comptes', null, 'personnes'], ['parametres', 'Paramètres', null, 'reglages'], ['echanges', 'Échanges XML', null, 'echanges']],
    ecrans: [['', <Comptes />], ['parametres', <Parametres />], ['echanges', <Echanges />]],
  },
};

/** Page d'arrivée de l'espace collecte selon le profil (E12 ou E16, navigation de E04). */
const ACCUEIL_COLLECTE = { RESPONSABLE_COLLECTE: 'demandes', CHEF_EQUIPE: 'terrain' };

function useNonLues() {
  const [n, setN] = useState(0);
  const lieu = useLocation();
  const actualiser = useCallback(() => {
    lire('/notifications').then((x) => setN(liste(x.notification).filter((y) => y.lue !== 'true').length)).catch(() => {});
  }, []);
  useEffect(actualiser, [lieu.pathname, actualiser]);
  return [n, actualiser];
}

export default function Espace({ cle }) {
  const espace = ESPACES[cle];
  const { compte, seDeconnecter } = useSession();
  const [nonLues, actualiser] = useNonLues();
  const permis = (profils) => !profils || profils.includes(compte.profil);
  const groupes = [
    {
      titre: espace.titre,
      liens: espace.menu.filter(([, , p]) => permis(p)).map(([chemin, libelle, , icone]) => ({
        to: `/${cle}${chemin ? `/${chemin}` : ''}`, libelle, icone, end: chemin === '',
      })),
    },
    { titre: 'Compte', liens: [{ to: `/${cle}/notifications`, libelle: 'Notifications', icone: 'cloche', badge: nonLues }] },
  ];

  return (
    <Coquille groupes={groupes} compte={compte} seDeconnecter={seDeconnecter} accueil={`/${cle}`}
              notifications={{ to: `/${cle}/notifications`, nonLues }}>
      <Routes>
        {espace.ecrans.filter(([, , p]) => permis(p)).map(([chemin, element]) => (
          <Route key={chemin || 'index'} index={chemin === ''} path={chemin || undefined}
                 element={element ?? <Navigate to={`/${cle}/${ACCUEIL_COLLECTE[compte.profil] ?? ''}`} replace />} />
        ))}
        <Route path="notifications" element={<Notifications onChangement={actualiser} />} />
        <Route path="*" element={<Navigate to={`/${cle}`} replace />} />
      </Routes>
    </Coquille>
  );
}
