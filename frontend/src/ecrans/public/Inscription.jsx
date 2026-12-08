// E03 « Demande d'inscription » — UC03 Demander son inscription (Visiteur).
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Retour, Titre, useAction } from '../../composants/commun.jsx';
import { envoyer } from '../../services/api.js';
import { NS } from '../../services/xml.js';

const CHAMPS = [
  ['nom', 'Nom'], ['prenom', 'Prénom'], ['telephone', 'Téléphone'], ['email', 'E-mail'], ['localite', 'Localité'],
];

/** Règles de la maquette : champs obligatoires, téléphone numérique, e-mail au bon format. */
export function controlerInscription(s) {
  const e = {};
  for (const [c] of CHAMPS) if (!s[c].trim()) e[c] = 'Champ obligatoire';
  if (!e.telephone && !/^\+?[0-9]{8,15}$/.test(s.telephone.replace(/\s/g, ''))) e.telephone = 'Format invalide';
  if (!e.email && !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(s.email.trim())) e.email = 'Format invalide';
  return e;
}

export default function Inscription() {
  const naviguer = useNavigate();
  const [s, setS] = useState({ nom: '', prenom: '', telephone: '', email: '', localite: '' });
  const [erreurs, setErreurs] = useState({});
  const { retour, envoi, executer } = useAction();

  async function soumettre(ev) {
    ev.preventDefault();
    const e = controlerInscription(s);
    setErreurs(e);
    if (Object.keys(e).length > 0) return;
    await executer(() => envoyer('POST', '/public/inscriptions', 'nouvelleInscription', NS.comptes, {
      nom: s.nom.trim(), prenom: s.prenom.trim(), telephone: s.telephone.replace(/\s/g, ''),
      email: s.email.trim(), localite: s.localite.trim(),
    }));
  }

  return (
    <main className="carte etroite">
      <Titre ecran="E03">Demande d'inscription</Titre>
      {retour?.succes ? (
        <>
          <Retour retour={retour} />
          <p><Link to="/">Retour à l'accueil</Link></p>
        </>
      ) : (
        <form onSubmit={soumettre} noValidate>
          {CHAMPS.map(([c, l]) => (
            <label key={c}>{l} *
              <input value={s[c]} onChange={(e) => setS({ ...s, [c]: e.target.value })}
                     type={c === 'email' ? 'email' : c === 'telephone' ? 'tel' : 'text'}
                     aria-invalid={Boolean(erreurs[c])} required />
              {erreurs[c] && <span className="erreur-champ">{erreurs[c]}</span>}
            </label>
          ))}
          <Retour retour={retour} />
          {retour && !retour.succes && retour.message === 'Un compte ou une demande existe déjà' && (
            <p><Link to="/connexion">Compte existant : se connecter</Link></p>
          )}
          <div className="actions">
            <button type="submit" disabled={envoi}>Envoyer ma demande</button>
            <button type="button" className="secondaire-plein" onClick={() => naviguer('/')}>Annuler</button>
          </div>
        </form>
      )}
    </main>
  );
}
