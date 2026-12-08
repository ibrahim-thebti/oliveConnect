// E02 « Carte interactive des vergers » — UC01 (Internaute ; vue étendue du Responsable de collecte).
import { useState } from 'react';
import { Link } from 'react-router-dom';
import CarteLeaflet from '../../composants/CarteLeaflet.jsx';
import {
  Charge, Pastille, Statut, Titre, couleurMaturite, libelle, useDonnees, useReferentiels,
} from '../../composants/commun.jsx';
import { lire, requete } from '../../services/api.js';
import { liste } from '../../services/xml.js';
import { useSession } from '../../services/session.jsx';

const STATUTS = ['PLANIFIEE', 'URGENTE', 'EN_COURS', 'TERMINEE'];

export default function CarteVergers() {
  const { compte } = useSession();
  const { varietes, seuil } = useReferentiels();
  const [saisie, setSaisie] = useState({ maturite: '', variete: '', statut: '' });
  const [filtres, setFiltres] = useState(saisie);
  const [selection, setSelection] = useState(null);
  const [sansCarte, setSansCarte] = useState(false);
  const etat = useDonnees(() => lire(`/public/carte${requete(filtres)}`).then((c) => liste(c.vergerCarte)), [filtres]);
  const etendue = compte?.profil === 'RESPONSABLE_COLLECTE';
  const nomVariete = (code) => varietes.find((v) => v.code === code)?.libelle ?? code;

  return (
    <main className="carte large">
      <Titre ecran="E02">Carte des vergers</Titre>
      <form className="filtres" onSubmit={(e) => { e.preventDefault(); setFiltres(saisie); setSelection(null); }}>
        <label>Maturité
          <select value={saisie.maturite} onChange={(e) => setSaisie({ ...saisie, maturite: e.target.value })}>
            <option value="">Toutes</option>
            <option value="40">40 % et plus</option>
            <option value={seuil}>Mûrs ({seuil} % et plus)</option>
            <option value="90">90 % et plus</option>
          </select>
        </label>
        <label>Variété d'olive
          <select value={saisie.variete} onChange={(e) => setSaisie({ ...saisie, variete: e.target.value })}>
            <option value="">Toutes</option>
            {varietes.map((v) => <option key={v.code} value={v.code}>{v.libelle}</option>)}
          </select>
        </label>
        <label>Statut de récolte
          <select value={saisie.statut} onChange={(e) => setSaisie({ ...saisie, statut: e.target.value })}>
            <option value="">Tous</option>
            {STATUTS.map((s) => <option key={s} value={s}>{libelle(s)}</option>)}
          </select>
        </label>
        <button type="submit">Appliquer les filtres</button>
      </form>
      <Charge etat={etat}>
        {(vergers) => (
          <>
            {vergers.length === 0 && <p className="info">Aucun verger ne correspond aux filtres</p>}
            {sansCarte
              ? <p className="info">Carte indisponible : affichage en liste</p>
              : (
                <CarteLeaflet
                  points={vergers.map((v) => ({
                    ...v,
                    couleur: couleurMaturite(v.niveauMaturite, seuil),
                    contour: v.mien === 'true' ? '#d9822b' : undefined,
                    titre: `${v.nom}${v.niveauMaturite ? ` — ${v.niveauMaturite} %` : ''}`,
                  }))}
                  onSelection={(id) => setSelection(vergers.find((v) => v.id === id))}
                  onIndisponible={() => setSansCarte(true)} />
              )}
            <p className="legende">
              <Pastille niveau={10} seuil={seuil} /> en maturation
              <Pastille niveau={seuil - 10} seuil={seuil} /> proche du seuil
              <Pastille niveau={seuil} seuil={seuil} /> mûr (≥ {seuil} %)
              {compte?.profil === 'AGRICULTEUR' && <><span className="pastille mien" /> mes vergers</>}
            </p>
            {selection && (
              <section className="fiche" aria-live="polite">
                <h2>{selection.nom}{selection.mien === 'true' && ' (mon verger)'}</h2>
                <p>Variétés : {liste(selection.variete).map(nomVariete).join(', ')}</p>
                <p>Maturité : {selection.niveauMaturite ? `${selection.niveauMaturite} %` : 'non mesurée'}</p>
                <p>Statut de récolte : {selection.statutRecolte ? <Statut code={selection.statutRecolte} /> : 'aucune récolte'}</p>
                {etendue && <p>Demandes en cours : {selection.demandesEnCours} · Alertes en cours : {selection.alertesEnCours}</p>}
              </section>
            )}
            {(sansCarte || vergers.length > 0) && (
              <table>
                <thead><tr><th>Verger</th><th>Variétés</th><th>Maturité</th><th>Statut</th>
                  {etendue && <><th>Demandes</th><th>Alertes</th></>}</tr></thead>
                <tbody>
                  {vergers.map((v) => (
                    <tr key={v.id} className={selection?.id === v.id ? 'choisi' : ''} onClick={() => setSelection(v)}>
                      <td>{v.nom}{v.mien === 'true' && ' ★'}</td>
                      <td>{liste(v.variete).map(nomVariete).join(', ')}</td>
                      <td><Pastille niveau={v.niveauMaturite} seuil={seuil} /> {v.niveauMaturite ? `${v.niveauMaturite} %` : '—'}</td>
                      <td><Statut code={v.statutRecolte} /></td>
                      {etendue && <><td>{v.demandesEnCours}</td><td>{v.alertesEnCours}</td></>}
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </>
        )}
      </Charge>
      {!compte && <p><Link to="/">Retour à l'accueil</Link></p>}
    </main>
  );
}
