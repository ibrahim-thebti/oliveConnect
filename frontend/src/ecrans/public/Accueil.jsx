// E01 « Accueil public » — UC02 Consulter les informations générales.
import { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Aide, Charge, Chiffre, accueil, dateFr, useDonnees,
} from '../../composants/commun.jsx';
import Icone from '../../composants/icones.jsx';
import Rameau, { MATURATION, Olive } from '../../composants/Rameau.jsx';
import { liste } from '../../services/xml.js';

const CLE_VISITE = 'oliveconnect.visite';
const ETAPES = ['E01', 'E02', 'E03', 'E04'];

/** Parcours d'une récolte : les olives mûrissent d'une étape à l'autre. */
const PARCOURS = [
  ['Déclarer la récolte', "L'adhérent indique son verger, la quantité estimée et la date souhaitée, depuis son téléphone."],
  ['Collecte planifiée', 'Le responsable de collecte valide la demande et organise la tournée, équipe et bennes comprises.'],
  ['Réception au pressoir', 'Les olives sont pesées et classées à leur arrivée ; le pressoir communique sa capacité du jour.'],
  ['Suivi', "L'adhérent suit l'avancement de chaque collecte et reçoit une notification à chaque étape."],
];

/** Visite guidée : rubriques d'aide des écrans publics, pas à pas. */
function VisiteGuidee({ rubriques, onFin }) {
  const [i, setI] = useState(0);
  const r = rubriques.find((x) => x.ecran === ETAPES[i]);
  return (
    <div className="visite" role="dialog" aria-label="Visite guidée">
      <div className="visite-points" aria-hidden="true">
        {ETAPES.map((e, j) => <span key={e} className={j <= i ? 'actif' : ''} />)}
      </div>
      <p className="discret">Étape {i + 1} sur {ETAPES.length}</p>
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
    <main className="accueil">
      <section className="heros">
        <div className="heros-texte">
          <p className="heros-campagne">
            <Icone nom="feuille" taille={16} />
            {etat.donnees?.campagne ? `Campagne ${etat.donnees.campagne} ouverte` : 'Coopérative oléicole'}
          </p>
          <h1>Du verger au pressoir, chaque récolte suivie.</h1>
          <p className="heros-presentation">
            La coopérative collecte les olives de ses adhérents, du verger jusqu'au pressoir. OliveConnect permet de
            déclarer les récoltes, de suivre les collectes et de signaler l'état des vergers.
          </p>
          <div className="heros-actions">
            <Link className="bouton grand" to="/inscription">Demander mon inscription</Link>
            <Link className="bouton grand secondaire-lien" to="/carte"><Icone nom="carte" /> Voir la carte des vergers</Link>
          </div>
          <p className="heros-aide">
            Déjà adhérent ? <Link to="/connexion">Se connecter</Link>
            <span className="heros-aide-sep" aria-hidden="true" />
            <button type="button" className="lien" onClick={() => setVisite(true)}>Visite guidée</button>
            <Aide ecran="E01" />
          </p>
        </div>
        <div className="heros-visuel">
          <Rameau className="heros-rameau" titre="Rameau d'olivier : les olives mûrissent du vert au noir" />
        </div>
      </section>

      {premiere && !visite && (
        <div className="bandeau conteneur">
          <Icone nom="info" />
          <span>Première visite ? Découvrez OliveConnect en quatre étapes.</span>
          <button type="button" className="petit" onClick={() => setVisite(true)}>Visite guidée</button>
          <button type="button" className="petit fantome" onClick={terminer}>Plus tard</button>
        </div>
      )}

      <section className="conteneur section-campagne" aria-labelledby="titre-campagne">
        <h2 id="titre-campagne" className="titre-section">Informations de la campagne</h2>
        <Charge etat={etat} lignes={2}>
          {(a) => (
            <>
              {visite && <VisiteGuidee rubriques={liste(a.rubrique)} onFin={terminer} />}
              <div className="grille-chiffres">
                <Chiffre icone="calendrier" valeur={a.campagne ? `Campagne ${a.campagne}` : 'Aucune campagne ouverte'}
                         libelle={a.debutCampagne ? `depuis le ${dateFr(a.debutCampagne)}` : 'campagne en cours'} />
                <Chiffre icone="verger" valeur={a.nombreVergers} libelle="vergers suivis" anime />
                <Chiffre icone="personnes" valeur={a.nombreAdherents} libelle="adhérents" anime />
                <Chiffre icone="balance" valeur={a.quantiteCollectee || 0} unite="kg" libelle="collectés" anime />
              </div>
              {liste(a.variete).length > 0 && (
                <div className="varietes">
                  <span className="varietes-titre">Variétés collectées</span>
                  <ul className="puces">
                    {liste(a.variete).map((v) => <li key={v.code ?? v.libelle} className="puce">{v.libelle}</li>)}
                  </ul>
                </div>
              )}
            </>
          )}
        </Charge>
      </section>

      <section className="conteneur section-parcours" aria-labelledby="titre-parcours">
        <h2 id="titre-parcours" className="titre-section">Comment ça marche</h2>
        <p className="discret section-intro">Quatre étapes, de la déclaration de l'adhérent jusqu'au suivi de sa collecte.</p>
        <ol className="parcours">
          {PARCOURS.map(([titre, texte], i) => (
            <li key={titre} className="parcours-etape">
              <span className="parcours-marque"><Olive couleur={MATURATION[i + 1]} taille={22} /></span>
              <h3>{titre}</h3>
              <p>{texte}</p>
            </li>
          ))}
        </ol>
      </section>
    </main>
  );
}
