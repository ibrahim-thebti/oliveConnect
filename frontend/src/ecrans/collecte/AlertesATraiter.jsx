// E14 « Alertes à traiter » — UC12 Traiter une alerte verger (extension UC11 : collecte urgente).
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import CarteLeaflet from '../../composants/CarteLeaflet.jsx';
import {
  Charge, Retour, Statut, Titre, dateHeureFr, libelle, useAction, useDonnees,
} from '../../composants/commun.jsx';
import { appeler, lire, motif } from '../../services/api.js';
import { liste, racine } from '../../services/xml.js';

const COULEURS = { NOUVELLE: '#a4261b', PRISE_EN_CHARGE: '#d9822b', TRAITEE: '#556b2f', REJETEE: '#9aa08c' };

export default function AlertesATraiter() {
  const naviguer = useNavigate();
  const [toutes, setToutes] = useState(false);
  const etat = useDonnees(() => lire(`/alertes${toutes ? '' : '?aTraiter=true'}`).then((a) => liste(a.alerte)), [toutes]);
  const [choix, setChoix] = useState(null);
  const [texte, setTexte] = useState('');
  const [erreur, setErreur] = useState('');
  const [sansCarte, setSansCarte] = useState(false);
  const { retour, envoi, executer } = useAction();

  async function action(chemin, avecTexte, messageVide) {
    if (avecTexte && !texte.trim()) {
      setErreur(messageVide);
      return;
    }
    setErreur('');
    await executer(async () => racine(await appeler('POST', `/alertes/${choix}/${chemin}`, avecTexte ? motif(texte.trim()) : undefined)), () => {
      setTexte('');
      etat.recharger();
    });
  }

  return (
    <main className="carte large">
      <Titre ecran="E14">Alertes à traiter</Titre>
      <label className="case"><input type="checkbox" checked={toutes} onChange={(e) => setToutes(e.target.checked)} /> Afficher aussi les alertes traitées et rejetées</label>
      <Retour retour={retour} />
      <Charge etat={etat}>
        {(alertes) => {
          const a = alertes.find((x) => x.id === choix);
          return (
            <>
              {!sansCarte && alertes.length > 0 && (
                <CarteLeaflet hauteur={280} onIndisponible={() => setSansCarte(true)} onSelection={setChoix}
                              points={alertes.map((x) => ({ id: x.id, latitude: x.latitude, longitude: x.longitude, couleur: COULEURS[x.statut], titre: `${libelle(x.type)} — ${x.nomVerger}` }))} />
              )}
              {sansCarte && <p className="info">Carte indisponible : affichage en liste</p>}
              {alertes.length === 0 ? <p className="info">Aucune alerte à traiter.</p> : (
                <table>
                  <thead><tr><th>Type</th><th>Verger</th><th>Date</th><th>Statut</th></tr></thead>
                  <tbody>
                    {alertes.map((x) => (
                      <tr key={x.id} className={choix === x.id ? 'choisi' : ''} onClick={() => setChoix(x.id)}>
                        <td>{libelle(x.type)}</td><td>{x.nomVerger}</td><td>{dateHeureFr(x.dateHeure)}</td><td><Statut code={x.statut} /></td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
              {a && (
                <section className="fiche">
                  <h2>{libelle(a.type)} — {a.nomVerger}</h2>
                  <ul className="details">
                    <li>Description : {a.description || '—'}</li>
                    <li>Position : {Number(a.latitude).toFixed(5)}, {Number(a.longitude).toFixed(5)}</li>
                    <li>Météo : {a.contexteMeteo
                      ? `${a.contexteMeteo.temperature} °C, pluie ${a.contexteMeteo.pluie} mm, humidité ${a.contexteMeteo.humidite} %`
                      : 'non disponible'}</li>
                    <li>Maturité : {a.contexteMaturite ? `${a.contexteMaturite.niveau} %` : 'non disponible'}</li>
                    <li>Statut : <Statut code={a.statut} />{a.decision && ` — ${a.decision}`}{a.motifRejet && ` — ${a.motifRejet}`}</li>
                  </ul>
                  {(a.statut === 'NOUVELLE' || a.statut === 'PRISE_EN_CHARGE') && (
                    <>
                      <label>Décision / motif
                        <textarea rows="2" value={texte} onChange={(e) => setTexte(e.target.value)} />
                        {erreur && <span className="erreur-champ">{erreur}</span>}
                      </label>
                      <div className="actions">
                        {a.statut === 'NOUVELLE' && <button type="button" disabled={envoi} onClick={() => action('prise-en-charge', false)}>Prendre en charge</button>}
                        <button type="button" disabled={envoi} onClick={() => action('traitement', true, 'Décision obligatoire')}>Marquer traitée</button>
                        <button type="button" className="danger" disabled={envoi} onClick={() => action('rejet', true, 'Motif obligatoire')}>Rejeter</button>
                        <button type="button" className="secondaire-plein" onClick={() => naviguer(`/collecte/tournees?verger=${a.idVerger}`)}>
                          Planifier une collecte urgente</button>
                      </div>
                    </>
                  )}
                </section>
              )}
            </>
          );
        }}
      </Charge>
    </main>
  );
}
