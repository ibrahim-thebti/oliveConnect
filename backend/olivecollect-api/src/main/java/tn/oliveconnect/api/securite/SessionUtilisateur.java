package tn.oliveconnect.api.securite;

import java.io.Serializable;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import tn.oliveconnect.comptes.CompteConnecte;
import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.comptes.Utilisateur;

/** Compte connecté, conservé dans la session HTTP (cookie HttpOnly, SameSite=Strict). */
public record SessionUtilisateur(String id, String nom, String prenom, String login, Profil profil)
        implements Serializable {

    private static final String ATTRIBUT = "oliveconnect.compte";

    public static SessionUtilisateur de(Utilisateur u) {
        return new SessionUtilisateur(u.getId(), u.getNom(), u.getPrenom(), u.getLogin(), u.getProfil());
    }

    /** Ouvre une nouvelle session (nouvel identifiant de session : pas de fixation de session). */
    public void ouvrir(HttpServletRequest requete) {
        HttpSession ancienne = requete.getSession(false);
        if (ancienne != null) {
            ancienne.invalidate();
        }
        requete.getSession(true).setAttribute(ATTRIBUT, this);
    }

    public static SessionUtilisateur courante(HttpServletRequest requete) {
        HttpSession s = requete.getSession(false);
        return s == null ? null : (SessionUtilisateur) s.getAttribute(ATTRIBUT);
    }

    public static void fermer(HttpServletRequest requete) {
        HttpSession s = requete.getSession(false);
        if (s != null) {
            s.invalidate();
        }
    }

    /** Représentation XML (élément compte de &lt;session&gt;), sans mot de passe. */
    public CompteConnecte compte() {
        CompteConnecte c = new CompteConnecte();
        c.setId(id);
        c.setNom(nom);
        c.setPrenom(prenom);
        c.setLogin(login);
        c.setProfil(profil);
        return c;
    }
}
