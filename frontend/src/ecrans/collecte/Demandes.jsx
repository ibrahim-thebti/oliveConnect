// E12 « Demandes à valider » — UC10 Valider une demande de récolte (Responsable de collecte).
import { useState } from 'react';
import {
  Charge, Retour, Titre, dateFr, dateHeureFr, kg, libelle, useAction, useDonnees,
} from '../../composants/commun.jsx';
import { appeler, lire, motif } from '../../services/api.js';
import { liste, racine } from '../../services/xml.js';

export default function Demandes() {
  const [urgentes, setUrgentes] = useState(false);
  const etat = useDonnees(() => lire(`/demandes${urgentes ? '?urgentes=true' : ''}`).then((r) => liste(r.recolte)), [urgentes]);
  const [detail, setDetail] = useState(null);
  const [motifRefus, setMotifRefus] = useState('');
  const [erreurMotif, setErreurMotif] = useState('');
  const { retour, setRetour, envoi, executer } = useAction();

  async function ouvrir(id) {
    setMotifRefus('');
    setErreurMotif('');
    try {
      setDetail(await lire(`/demandes/${id}`));
    } catch (e) {
      setRetour({ succes: false, message: e.message });
    }
  }

  const apres = () => {
    setDetail(null);
    etat.recharger();
  };

  async function valider() {
    await executer(async () => racine(await appeler('POST', `/demandes/${detail.recolte.id}/validation`)), apres);
  }

  async function refuser() {
    if (!motifRefus.trim()) {
      setErreurMotif('Motif obligatoire');
      return;
    }
    setErreurMotif('');
    await executer(async () => racine(await appeler('POST', `/demandes/${detail.recolte.id}/refus`, motif(motifRefus.trim()))), apres);
  }

  return (
    <main className="carte large">
      <Titre ecran="E12">Demandes à valider</Titre>
      <label className="choix-vue">Filtre
        <select value={urgentes ? 'urgentes' : 'toutes'} onChange={(e) => setUrgentes(e.target.value === 'urgentes')}>
          <option value="toutes">Toutes</option>
          <option value="urgentes">Urgentes</option>
        </select>
      </label>
      <Retour retour={retour} />
      <Charge etat={etat}>
        {(demandes) => (demandes.length === 0 ? <p className="info">Aucune demande en attente.</p> : (
          <table>
            <thead><tr><th>Agriculteur</th><th>Verger</th><th>Type</th><th>Date souhaitée</th><th>Quantité</th><th>Maturité</th></tr></thead>
            <tbody>
              {demandes.map((r) => (
                <tr key={r.id} className={`${detail?.recolte.id === r.id ? 'choisi' : ''} ${r.type === 'URGENTE' ? 'urgente' : ''}`}
                    onClick={() => ouvrir(r.id)}>
                  <td>{r.nomAgriculteur}</td><td>{r.nomVerger}</td><td>{libelle(r.type)}</td>
                  <td>{dateFr(r.dateSouhaitee)}</td><td>{kg(r.quantiteEstimee)}</td>
                  <td>{r.niveauMaturiteConstate ? `${r.niveauMaturiteConstate} % (constatée)` : '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        ))}
      </Charge>
      {detail && (
        <section className="fiche">
          <h2>{detail.recolte.nomVerger} — {detail.recolte.nomAgriculteur}</h2>
          <ul className="details">
            <li>{libelle(detail.recolte.type)} · déclarée le {dateHeureFr(detail.recolte.dateDeclaration)}</li>
            <li>Date souhaitée : {dateFr(detail.recolte.dateSouhaitee)} · quantité estimée : {kg(detail.recolte.quantiteEstimee)}</li>
            {detail.recolte.motifUrgence && <li>Motif d'urgence : {detail.recolte.motifUrgence}</li>}
            {detail.superficie && <li>Superficie : {detail.superficie} ha</li>}
            <li>Maturité : {detail.niveauMaturite ? `${detail.niveauMaturite} %` : 'non mesurée'}</li>
            <li>Météo : {detail.releveMeteo
              ? `${detail.releveMeteo.temperature} °C, pluie ${detail.releveMeteo.pluie} mm, humidité ${detail.releveMeteo.humidite} % (${dateHeureFr(detail.releveMeteo.dateHeure)})`
              : 'aucun relevé'}</li>
          </ul>
          <label>Motif du refus
            <input value={motifRefus} onChange={(e) => setMotifRefus(e.target.value)} />
            {erreurMotif && <span className="erreur-champ">{erreurMotif}</span>}
          </label>
          <div className="actions">
            <button type="button" disabled={envoi} onClick={valider}>Valider</button>
            <button type="button" className="danger" disabled={envoi} onClick={refuser}>Refuser</button>
          </div>
        </section>
      )}
    </main>
  );
}
