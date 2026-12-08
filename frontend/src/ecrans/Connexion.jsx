// Écran E04 « Connexion » (maquette de l'étape 1.4, UC24).
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Titre } from '../composants/commun.jsx';
import Icone, { Logo } from '../composants/icones.jsx';
import Rameau from '../composants/Rameau.jsx';
import { ESPACE_PAR_PROFIL, useSession } from '../services/session.jsx';

/** destination(compte) : page d'arrivée (l'intranet a ses propres pages). */
export default function Connexion({ destination = (c) => ESPACE_PAR_PROFIL[c.profil] ?? '/', inscription = true }) {
  const { seConnecter } = useSession();
  const naviguer = useNavigate();
  const [identifiant, setIdentifiant] = useState('');
  const [motDePasse, setMotDePasse] = useState('');
  const [visible, setVisible] = useState(false);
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
    <main className="auth">
      <div className="auth-carte">
        <div className="auth-marque" aria-hidden="true">
          <Logo taille={36} sousTitre={inscription ? undefined : 'Intranet de saisie'} />
          <Rameau className="auth-rameau" />
          <p className="auth-slogan">
            {inscription ? 'Vos vergers, vos récoltes et vos collectes au même endroit.' : 'Saisie des vergers, équipements et pressoirs de la coopérative.'}
          </p>
        </div>
        <div className="auth-formulaire">
          <Titre ecran="E04" sousTitre={inscription ? 'Accédez à votre espace adhérent ou employé.' : 'Réservé aux employés de la coopérative.'}>
            Connexion
          </Titre>
          <form onSubmit={soumettre} noValidate>
            <label>
              Identifiant
              <input value={identifiant} onChange={(e) => setIdentifiant(e.target.value)}
                     autoComplete="username" required autoFocus aria-invalid={erreur === 'Champ obligatoire' && !identifiant.trim()} />
            </label>
            <label>
              Mot de passe
              <span className="champ-avec-bouton">
                <input type={visible ? 'text' : 'password'} value={motDePasse} onChange={(e) => setMotDePasse(e.target.value)}
                       autoComplete="current-password" required aria-invalid={erreur === 'Champ obligatoire' && !motDePasse} />
                <button type="button" className="bouton-icone" aria-pressed={visible}
                        aria-label={visible ? 'Masquer le mot de passe' : 'Afficher le mot de passe'} onClick={() => setVisible(!visible)}>
                  <Icone nom={visible ? 'oeilBarre' : 'oeil'} />
                </button>
              </span>
            </label>
            {erreur && <p className="erreur" role="alert"><Icone nom="erreur" taille={18} /> {erreur}</p>}
            <button type="submit" className="pleine-largeur" disabled={envoi} aria-busy={envoi}>
              {envoi && <span className="rotation" aria-hidden="true" />}
              {envoi ? 'Connexion…' : 'Se connecter'}
            </button>
          </form>
          {inscription && (
            <p className="lien-secondaire">
              Pas encore adhérent ? <Link to="/inscription">Demander mon inscription</Link>
            </p>
          )}
        </div>
      </div>
    </main>
  );
}
