// E01 « Accueil public » — UC02 Consulter les informations générales.
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Aide, Charge, accueil, dateFr, kg, useDonnees } from '../../composants/commun.jsx';
import { liste } from '../../services/xml.js';

const CLE_VISITE = 'oliveconnect.visite';
const ETAPES = ['E01', 'E02', 'E03', 'E04'];

/** Visite guidée : rubriques d'aide des écrans publics, pas à pas. */
function VisiteGuidee({ rubriques, onFin }) {
  const [i, setI] = useState(0);
  const r = rubriques.find((x) => x.ecran === ETAPES[i]);
  return (
    <div className="visite" role="dialog" aria-label="Visite guidée">
      <p className="discret">Étape {i + 1} / {ETAPES.length}</p>
      <h2>{r?.titre ?? ETAPES[i]}</h2>
      <p>{r?.texte}</p>
      <div className="actions">
        <button type="button" className="secondaire-plein" disabled={i === 0} onClick={() => setI(i - 1)}>Précédent</button>
        {i < ETAPES.length - 1
          ? <button type="button" onClick={() => setI(i + 1)}>Suivant</button>
          : <button type="button" onClick={onFin}>Terminer</button>}
      </div>
    </div>
  );
}

export default function Accueil() {
  const etat = useDonnees(accueil);
  const [premiere, setPremiere] = useState(() => !localStorage.getItem(CLE_VISITE));
  const [visite, setVisite] = useState(false);

  function terminer() {
    localStorage.setItem(CLE_VISITE, 'faite');
    setPremiere(false);
    setVisite(false);
  }

  return (
    <main className="carte">
      <div className="titre-ecran">
        <h1>Coopérative oléicole — OliveConnect</h1>
        <Aide ecran="E01" />
      </div>
      <p className="presentation">
        La coopérative collecte les olives de ses adhérents, du verger jusqu'au pressoir. OliveConnect permet de
        déclarer les récoltes, de suivre les collectes et de signaler l'état des vergers.
      </p>
      {premiere && !visite && (
        <div className="bandeau">
          <span>Première visite ? Découvrez OliveConnect en quatre étapes.</span>
          <button type="button" onClick={() => setVisite(true)}>Visite guidée</button>
          <button type="button" className="secondaire-plein" onClick={terminer}>Plus tard</button>
        </div>
      )}
      <Charge etat={etat}>
        {(a) => (
          <>
            {visite && <VisiteGuidee rubriques={liste(a.rubrique)} onFin={terminer} />}
            <h2>Informations de la campagne</h2>
            <ul className="chiffres">
              <li><strong>{a.campagne ? `Campagne ${a.campagne}` : 'Aucune campagne ouverte'}</strong>
                {a.debutCampagne && <span>depuis le {dateFr(a.debutCampagne)}</span>}</li>
              <li><strong>{a.nombreVergers}</strong><span>vergers suivis</span></li>
              <li><strong>{a.nombreAdherents}</strong><span>adhérents</span></li>
              <li><strong>{kg(a.quantiteCollectee)}</strong><span>collectés</span></li>
            </ul>
            <p>Variétés collectées : {liste(a.variete).map((v) => v.libelle).join(', ')}.</p>
          </>
        )}
      </Charge>
      <div className="actions">
        <Link className="bouton" to="/carte">Voir la carte des vergers</Link>
        <Link className="bouton" to="/inscription">Demander mon inscription</Link>
        <Link className="bouton" to="/connexion">Se connecter</Link>
        <button type="button" className="secondaire-plein" onClick={() => setVisite(true)}>? Aide / visite guidée</button>
      </div>
    </main>
  );
}
