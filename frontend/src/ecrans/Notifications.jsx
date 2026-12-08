// E11 « Notifications » — UC09 Consulter ses notifications.
// [D] Écran partagé par tous les profils (les employés sont aussi notifiés).
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Charge, Retour, Titre, dateHeureFr, useAction, useDonnees } from '../composants/commun.jsx';
import { appeler, lire } from '../services/api.js';
import { liste, racine } from '../services/xml.js';

export default function Notifications({ onChangement }) {
  const naviguer = useNavigate();
  const etat = useDonnees(() => lire('/notifications').then((n) => liste(n.notification)));
  const [ouverte, setOuverte] = useState(null);
  const { retour, executer } = useAction();

  async function ouvrir(n) {
    setOuverte(n);
    if (n.lue !== 'true') {
      await appeler('POST', `/notifications/${n.id}/lecture`);
      etat.recharger();
      onChangement?.();
    }
  }

  async function toutLire() {
    await executer(async () => racine(await appeler('POST', '/notifications/lecture')), () => {
      etat.recharger();
      onChangement?.();
    });
  }

  return (
    <main className="carte">
      <Titre ecran="E11">Notifications</Titre>
      <Retour retour={retour} />
      <Charge etat={etat}>
        {(notifications) => (notifications.length === 0 ? <p className="info">Aucune notification</p> : (
          <>
            <ul className="notifications">
              {notifications.map((n) => (
                <li key={n.id}>
                  <button type="button" className={`ligne-notification ${n.lue === 'true' ? '' : 'non-lue'} ${ouverte?.id === n.id ? 'choisi' : ''}`}
                          onClick={() => ouvrir(n)}>
                    <span className="discret">{dateHeureFr(n.dateHeure)}</span> {n.objet}
                  </button>
                </li>
              ))}
            </ul>
            {ouverte && (
              <section className="fiche">
                <h2>{ouverte.objet}</h2>
                <p>{ouverte.message}</p>
                {ouverte.lien && <button type="button" onClick={() => naviguer(ouverte.lien)}>Voir l'élément concerné</button>}
              </section>
            )}
            <div className="actions">
              <button type="button" className="secondaire-plein" onClick={toutLire}>Tout marquer comme lu</button>
            </div>
          </>
        ))}
      </Charge>
    </main>
  );
}
