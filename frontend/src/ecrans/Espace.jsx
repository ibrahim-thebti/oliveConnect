// Espaces de l'Application web (parties du composant « Application web », étape 3.2) : menu propre à chaque
// profil (§I.7) et écrans des maquettes 1.4. La navigation suit la carte de navigation de la 1.4.
import { useCallback, useEffect, useState } from 'react';
import { NavLink, Navigate, Route, Routes, useLocation } from 'react-router-dom';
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

/** menu : [chemin, libellé, profils (facultatif)] ; ecrans : [chemin, élément, profils (facultatif)]. */
export const ESPACES = {
  agriculteur: {
    titre: 'Espace agriculteur',
    profils: ['AGRICULTEUR'],
    menu: [['', 'Vergers'], ['recolte', 'Récolte'], ['alerte', 'Alerte'], ['suivi', 'Suivi'], ['collectes', 'Collecte prévue']],
    ecrans: [
      ['', <MesVergers />], ['vergers/:id', <FicheVerger />], ['recolte', <DeclarerRecolte />],
      ['collectes', <CollectePrevue />], ['alerte', <SignalerAlerte />], ['suivi', <Suivi />],
    ],
  },
  collecte: {
    titre: 'Espace collecte et terrain',
    profils: ['RESPONSABLE_COLLECTE', 'CHEF_EQUIPE'],
    menu: [['demandes', 'Demandes', RCO], ['tournees', 'Tournées', RCO], ['alertes', 'Alertes', RCO], ['carte', 'Carte', RCO],
      ['tableau-bord', 'Tableau de bord', RCO], ['terrain', 'Tournée du jour', CHEF]],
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
    menu: [['', 'Ressources'], ['affectations', 'Affectations'], ['calendrier', 'Calendrier'], ['approvisionnements', 'Approvisionnements']],
    ecrans: [
      ['', <Ressources />], ['affectations', <Affectations />], ['calendrier', <Calendrier />], ['approvisionnements', <Approvisionnements />],
    ],
  },
  pressoir: {
    titre: 'Espace pressoir',
    profils: ['RESPONSABLE_PRESSOIR'],
    menu: [['', 'Réceptions'], ['capacite', 'Capacité']],
    ecrans: [['', <Reception />], ['capacite', <Capacite />]],
  },
  administration: {
    titre: "Console d'administration",
    profils: ['ADMINISTRATEUR'],
    menu: [['', 'Comptes'], ['parametres', 'Paramètres'], ['echanges', 'Échanges XML']],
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
  const { compte } = useSession();
  const [nonLues, actualiser] = useNonLues();
  const permis = (profils) => !profils || profils.includes(compte.profil);

  return (
    <>
      <nav className="menu" aria-label={espace.titre}>
        {espace.menu.filter(([, , p]) => permis(p)).map(([chemin, libelle]) => (
          <NavLink key={chemin} to={`/${cle}${chemin ? `/${chemin}` : ''}`} end={chemin === ''}>{libelle}</NavLink>
        ))}
        <NavLink to={`/${cle}/notifications`}>
          Notifications{nonLues > 0 && <span className="badge" aria-label={`${nonLues} non lues`}>{nonLues}</span>}
        </NavLink>
      </nav>
      <Routes>
        {espace.ecrans.filter(([, , p]) => permis(p)).map(([chemin, element]) => (
          <Route key={chemin || 'index'} index={chemin === ''} path={chemin || undefined}
                 element={element ?? <Navigate to={`/${cle}/${ACCUEIL_COLLECTE[compte.profil] ?? ''}`} replace />} />
        ))}
        <Route path="notifications" element={<Notifications onChangement={actualiser} />} />
        <Route path="*" element={<Navigate to={`/${cle}`} replace />} />
      </Routes>
    </>
  );
}
