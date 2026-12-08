// E05 « Mes vergers » — UC04 Gérer ses vergers.
import { Link, useNavigate } from 'react-router-dom';
import {
  Charge, EtatVide, Pastille, Retour, Statut, Titre, libelle, useAction, useDonnees, useReferentiels,
} from '../../composants/commun.jsx';
import { appeler, lire } from '../../services/api.js';
import { liste, racine } from '../../services/xml.js';

async function charger() {
  const [v, r] = await Promise.all([lire('/vergers'), lire('/recoltes')]);
  const recoltes = liste(r.collecte).map((c) => c.recolte);
  return liste(v.verger).map((verger) => {
    // Récolte la plus récente du verger (les récoltes arrivent de la plus récente à la plus ancienne)
    const derniere = recoltes.find((x) => x.idVerger === verger.id
      && x.statutDemande !== 'ANNULEE' && x.statutDemande !== 'REFUSEE');
    return { ...verger, statut: derniere?.statut };
  });
}

export default function MesVergers() {
  const naviguer = useNavigate();
  const { varietes, seuil } = useReferentiels();
  const etat = useDonnees(charger);
  const { retour, executer } = useAction();
  const nomVariete = (c) => varietes.find((v) => v.code === c)?.libelle ?? c;

  async function supprimer(v) {
    if (!window.confirm('Supprimer ce verger ?')) return;
    await executer(async () => racine(await appeler('DELETE', `/vergers/${v.id}`)), etat.recharger);
  }

  return (
    <main className="carte">
      <Titre ecran="E05" sousTitre="Vos vergers, leur maturité et le statut de leur dernière récolte.">Mes vergers</Titre>
      <Retour retour={retour} />
      <Charge etat={etat}>
        {(vergers) => (vergers.length === 0
          ? <EtatVide icone="verger" titre="Aucun verger" action={<Link className="bouton" to="/agriculteur/vergers/nouveau">Ajouter un verger</Link>}>Ajoutez votre premier verger pour pouvoir déclarer une récolte.</EtatVide>
          : (
            <table>
              <thead><tr><th>Nom</th><th>Superficie</th><th>Variété</th><th>Maturité</th><th>Statut</th><th /></tr></thead>
              <tbody>
                {vergers.map((v) => (
                  <tr key={v.id}>
                    <td>{v.nom}</td>
                    <td>{v.superficie} ha</td>
                    <td>{liste(v.variete).map(nomVariete).join(', ')}</td>
                    <td><Pastille niveau={v.niveauMaturite} seuil={seuil} /> {v.niveauMaturite ? `${v.niveauMaturite} %` : '—'}</td>
                    <td><Statut code={v.statut} /></td>
                    <td className="boutons-ligne">
                      <button type="button" className="petit" onClick={() => naviguer(`/agriculteur/vergers/${v.id}`)}>Modifier</button>
                      <button type="button" className="petit danger" onClick={() => supprimer(v)}>Supprimer</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          ))}
      </Charge>
      <div className="actions">
        <Link className="bouton" to="/agriculteur/vergers/nouveau">Ajouter un verger</Link>
        <Link className="bouton secondaire-lien" to="/agriculteur/recolte">Déclarer une récolte</Link>
        <Link className="bouton secondaire-lien" to="/agriculteur/collectes">Ma collecte prévue</Link>
      </div>
    </main>
  );
}
