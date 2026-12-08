// E19 « Calendrier des tournées » — UC17 Consulter le calendrier des tournées (logistique, collecte).
import { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Charge, Retour, Titre, aujourdhui, dateFr, kg, libelle, plusJours, useDonnees,
} from '../../composants/commun.jsx';
import { lire, requete } from '../../services/api.js';
import { liste } from '../../services/xml.js';

function lundi(iso) {
  const d = new Date(`${iso}T12:00:00`);
  return plusJours(iso, -((d.getDay() + 6) % 7));
}

const JOURS = ['Lun', 'Mar', 'Mer', 'Jeu', 'Ven', 'Sam', 'Dim'];

export default function Calendrier({ retourPlanification }) {
  const [semaine, setSemaine] = useState(lundi(aujourdhui()));
  const [type, setType] = useState('');
  const etat = useDonnees(() => lire(`/ressources/calendrier${requete({ semaine, type })}`), [semaine, type]);
  const [detail, setDetail] = useState(null);
  const [erreur, setErreur] = useState(null);

  async function ouvrir(idTournee) {
    try {
      setDetail(await lire(`/tournees/${idTournee}`));
      setErreur(null);
    } catch (e) {
      setErreur({ succes: false, message: e.message });
    }
  }

  return (
    <main className="carte large">
      <Titre ecran="E19">Calendrier des tournées</Titre>
      <div className="filtres">
        <label>Type de ressource
          <select value={type} onChange={(e) => setType(e.target.value)}>
            <option value="">Tous</option>
            {['OUVRIER', 'TRACTEUR', 'BENNE', 'MATERIEL'].map((t) => <option key={t} value={t}>{libelle(t)}</option>)}
          </select>
        </label>
        <label>Semaine
          <input type="date" value={semaine} onChange={(e) => e.target.value && setSemaine(lundi(e.target.value))} />
        </label>
        <button type="button" className="secondaire-plein" onClick={() => setSemaine(plusJours(semaine, -7))}>◀ Précédente</button>
        <button type="button" className="secondaire-plein" onClick={() => setSemaine(plusJours(semaine, 7))}>Suivante ▶</button>
      </div>
      <Charge etat={etat}>
        {(c) => {
          const lignes = liste(c.ligne);
          const occupee = lignes.some((l) => liste(l.jour).some((j) => j.idTournee));
          return (
            <>
              <p className="discret">Semaine du {dateFr(c.debut)} au {dateFr(c.fin)}</p>
              {!occupee && <p className="info">Aucune tournée cette semaine</p>}
              <div className="defilement">
                <table className="calendrier">
                  <thead><tr><th>Ressource</th>{JOURS.map((j, i) => <th key={j}>{j} {dateFr(plusJours(c.debut, i)).slice(0, 5)}</th>)}</tr></thead>
                  <tbody>
                    {lignes.map((l) => (
                      <tr key={l.code}>
                        <td>{l.libelle}</td>
                        {liste(l.jour).map((j) => (
                          <td key={j.date} className={j.indisponible === 'true' ? 'indisponible' : j.idTournee ? 'occupe' : ''}>
                            {j.idTournee && <button type="button" className="petit" onClick={() => ouvrir(j.idTournee)}>Tournée</button>}
                            {j.indisponible === 'true' && <span title="Indisponible">✕</span>}
                          </td>
                        ))}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </>
          );
        }}
      </Charge>
      <Retour retour={erreur} />
      {detail && (
        <section className="fiche">
          <h2>Tournée du {dateFr(detail.date)} — {libelle(detail.statut)}</h2>
          <ul className="details">
            <li>Chef d'équipe : {detail.nomChef} · pressoir : {detail.nomPressoir}</li>
            <li>Vergers : {liste(detail.affectation).filter((a) => a.annulee !== 'true').map((a) => a.nomVerger).join(', ')}</li>
            <li>Quantité estimée : {kg(detail.quantiteEstimee)} · ressources : {liste(detail.ressource).join(', ') || '—'}</li>
          </ul>
        </section>
      )}
      {retourPlanification && <p><Link to={retourPlanification}>Retour à la planification</Link></p>}
    </main>
  );
}
