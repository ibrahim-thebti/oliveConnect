package tn.oliveconnect.alertes;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.comptes.Utilisateur;
import tn.oliveconnect.donnees.Depots;
import tn.oliveconnect.donnees.Identifiants;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.metier.ErreurMetier.Nature;
import tn.oliveconnect.metier.Horloge;

/**
 * Frontière PasserelleNotification (2.3, Gestion des alertes) : diffuser(notification), et consultation des
 * notifications (UC09 « Consulter ses notifications », écran E11).
 * <p>
 * [D] Le « Système de notification » est simulé : une notification est un document de la collection
 * « notifications », affiché à son destinataire dans l'application (badge et écran Notifications).
 * Notification.creer(destinataires, objet, message) produit un document par destinataire.
 */
@ApplicationScoped
public class PasserelleNotification {

    @Inject
    Depots depots;

    public PasserelleNotification() {
    }

    public PasserelleNotification(Depots depots) {
        this.depots = depots;
    }

    /** Notification.creer + diffuser, pour un destinataire. */
    public void diffuser(String idDestinataire, String objet, String message, String lien) {
        Notification n = new Notification();
        n.setId(Identifiants.nouveau("n"));
        n.setIdDestinataire(idDestinataire);
        n.setDateHeure(Horloge.maintenant());
        n.setObjet(objet);
        n.setMessage(message);
        n.setLue(false);
        n.setLien(lien);
        depots.notifications().enregistrer(n);
    }

    public void diffuser(Collection<String> destinataires, String objet, String message, String lien) {
        destinataires.stream().distinct().forEach(d -> diffuser(d, objet, message, lien));
    }

    /** Diffuse à tous les comptes actifs d'un profil (ex. « notifie le Responsable de collecte »). */
    public void diffuserAuProfil(Profil profil, String objet, String message, String lien) {
        diffuser(depots.utilisateurs().filtrer(u -> u.getProfil() == profil && u.isActif()).stream()
                .map(Utilisateur::getId).toList(), objet, message, lien);
    }

    /** UC09 étape 2 : les notifications du compte, les non lues en premier, puis les plus récentes. */
    public List<Notification> mesNotifications(String idCompte) {
        return depots.notifications().filtrer(n -> n.getIdDestinataire().equals(idCompte)).stream()
                .sorted(Comparator.comparing(Notification::isLue)
                        .thenComparing(Notification::getDateHeure, Comparator.reverseOrder()))
                .toList();
    }

    /** UC09 étape 4 : la notification ouverte est marquée comme lue. */
    public Notification marquerLue(String idCompte, String idNotification) {
        Notification n = depots.notifications().exiger(idNotification, "Notification introuvable");
        if (!n.getIdDestinataire().equals(idCompte)) {
            throw new ErreurMetier(Nature.INTERDIT, "Accès non autorisé pour ce profil");
        }
        if (!n.isLue()) {
            n.setLue(true);
            depots.notifications().enregistrer(n);
        }
        return n;
    }

    /** E11 « Tout marquer comme lu ». */
    public void toutMarquerLu(String idCompte) {
        depots.notifications().filtrer(n -> n.getIdDestinataire().equals(idCompte) && !n.isLue())
                .forEach(n -> {
                    n.setLue(true);
                    depots.notifications().enregistrer(n);
                });
    }
}
