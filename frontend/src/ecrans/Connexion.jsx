// Écran E04 « Connexion » (maquette de l'étape 1.4, UC24).
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Titre } from '../composants/commun.jsx';
import { ESPACE_PAR_PROFIL, useSession } from '../services/session.jsx';

/** destination(compte) : page d'arrivée (l'intranet a ses propres pages). */
export default function Connexion({ destination = (c) => ESPACE_PAR_PROFIL[c.profil] ?? '/', inscription = true }) {
  const { seConnecter } = useSession();
  const naviguer = useNavigate();
  const [identifiant, setIdentifiant] = useState('');
  const [motDePasse, setMotDePasse] = useState('');
  const [erreur, setErreur] = useState('');
  const [envoi, setEnvoi] = useState(false);

  async function soumettre(e) {
    e.preventDefault();
    // Validation de la maquette : deux champs obligatoires
    if (!identifiant.trim() || !motDePasse) {
      setErreur('Champ obligatoire');
      return;
    }
    setErreur('');
    setEnvoi(true);
    try {
      const compte = await seConnecter(identifiant.trim(), motDePasse);
      naviguer(destination(compte), { replace: true });
    } catch (err) {
      setErreur(err.message);
    } finally {
      setEnvoi(false);
    }
  }

  return (
    <main className="carte etroite">
      <Titre ecran="E04">Connexion</Titre>
      <form onSubmit={soumettre} noValidate>
        <label>
          Identifiant
          <input value={identifiant} onChange={(e) => setIdentifiant(e.target.value)}
                 autoComplete="username" required autoFocus />
        </label>
        <label>
          Mot de passe
          <input type="password" value={motDePasse} onChange={(e) => setMotDePasse(e.target.value)}
                 autoComplete="current-password" required />
        </label>
        {erreur && <p className="erreur" role="alert">{erreur}</p>}
        <button type="submit" disabled={envoi}>{envoi ? 'Connexion…' : 'Se connecter'}</button>
      </form>
      {inscription && (
        <p className="lien-secondaire">
          Pas de compte ? <Link to="/inscription">Demander mon inscription</Link>
        </p>
      )}
    </main>
  );
}
