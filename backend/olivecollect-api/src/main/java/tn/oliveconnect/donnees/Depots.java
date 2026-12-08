package tn.oliveconnect.donnees;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import tn.oliveconnect.alertes.AlerteVerger;
import tn.oliveconnect.alertes.Notification;
import tn.oliveconnect.collectes.CampagneRecolte;
import tn.oliveconnect.collectes.Reception;
import tn.oliveconnect.collectes.Recolte;
import tn.oliveconnect.collectes.Tournee;
import tn.oliveconnect.commun.Parametres;
import tn.oliveconnect.comptes.Agriculteur;
import tn.oliveconnect.comptes.DemandeInscription;
import tn.oliveconnect.comptes.Utilisateur;
import tn.oliveconnect.echanges.DocumentXML;
import tn.oliveconnect.pressoirs.Pressoir;
import tn.oliveconnect.ressources.Approvisionnement;
import tn.oliveconnect.ressources.Benne;
import tn.oliveconnect.ressources.Materiel;
import tn.oliveconnect.ressources.OuvrierSaisonnier;
import tn.oliveconnect.ressources.Ressource;
import tn.oliveconnect.ressources.Tracteur;
import tn.oliveconnect.vergers.Verger;

/**
 * Collections de la base « olivecollect » (une par classe d'entité persistée, 3.1 « base olivecollect »).
 * Chaque collection est un dossier de la base BaseX ; chaque objet y est un document XML valide.
 */
@ApplicationScoped
public class Depots {

    /** Identifiant du document unique des paramètres (UC22). */
    public static final String PARAMETRES = "parametres";

    @Inject
    EntrepotXML entrepot;

    private Depot<Utilisateur> utilisateurs;
    private Depot<DemandeInscription> inscriptions;
    private Depot<Verger> vergers;
    private Depot<AlerteVerger> alertes;
    private Depot<Notification> notifications;
    private Depot<CampagneRecolte> campagnes;
    private Depot<Recolte> recoltes;
    private Depot<Tournee> tournees;
    private Depot<Reception> receptions;
    private Depot<Ressource> ressources;
    private Depot<Approvisionnement> approvisionnements;
    private Depot<Pressoir> pressoirs;
    private Depot<DocumentXML> documents;
    private Depot<Parametres> parametres;

    public Depots() {
    }

    /** Pour les tests : dépôts sur un entrepôt donné. */
    public Depots(EntrepotXML entrepot) {
        this.entrepot = entrepot;
        initialiser();
    }

    @PostConstruct
    void initialiser() {
        var comptes = new tn.oliveconnect.comptes.ObjectFactory();
        utilisateurs = new Depot<>(entrepot, "utilisateurs", Utilisateur.class, Utilisateur::getId,
                u -> u instanceof Agriculteur a ? comptes.createAgriculteur(a) : comptes.createUtilisateur(u));
        inscriptions = new Depot<>(entrepot, "inscriptions", DemandeInscription.class, DemandeInscription::getId,
                comptes::createDemandeInscription);
        vergers = new Depot<>(entrepot, "vergers", Verger.class, Verger::getId,
                new tn.oliveconnect.vergers.ObjectFactory()::createVerger);
        var alertesF = new tn.oliveconnect.alertes.ObjectFactory();
        alertes = new Depot<>(entrepot, "alertes", AlerteVerger.class, AlerteVerger::getId, alertesF::createAlerte);
        notifications = new Depot<>(entrepot, "notifications", Notification.class, Notification::getId,
                alertesF::createNotification);
        var collectesF = new tn.oliveconnect.collectes.ObjectFactory();
        campagnes = new Depot<>(entrepot, "campagnes", CampagneRecolte.class, c -> "campagne-" + c.getAnnee(),
                collectesF::createCampagneRecolte);
        recoltes = new Depot<>(entrepot, "recoltes", Recolte.class, Recolte::getId, collectesF::createRecolte);
        tournees = new Depot<>(entrepot, "tournees", Tournee.class, Tournee::getId, collectesF::createTournee);
        receptions = new Depot<>(entrepot, "receptions", Reception.class, Reception::getId,
                collectesF::createReception);
        var ressourcesF = new tn.oliveconnect.ressources.ObjectFactory();
        ressources = new Depot<>(entrepot, "ressources", Ressource.class, Ressource::getCode, r -> switch (r) {
            case OuvrierSaisonnier o -> ressourcesF.createOuvrier(o);
            case Tracteur t -> ressourcesF.createTracteur(t);
            case Benne b -> ressourcesF.createBenne(b);
            case Materiel m -> ressourcesF.createMateriel(m);
            default -> throw new IllegalArgumentException("Type de ressource inconnu : " + r.getClass());
        });
        approvisionnements = new Depot<>(entrepot, "approvisionnements", Approvisionnement.class,
                Approvisionnement::getId, ressourcesF::createApprovisionnement);
        pressoirs = new Depot<>(entrepot, "pressoirs", Pressoir.class, Pressoir::getId,
                new tn.oliveconnect.pressoirs.ObjectFactory()::createPressoir);
        documents = new Depot<>(entrepot, "documents", DocumentXML.class, DocumentXML::getId,
                new tn.oliveconnect.echanges.ObjectFactory()::createDocumentXML);
        parametres = new Depot<>(entrepot, "parametres", Parametres.class, p -> PARAMETRES, p -> p);
    }

    public EntrepotXML entrepot() { return entrepot; }
    public Depot<Utilisateur> utilisateurs() { return utilisateurs; }
    public Depot<DemandeInscription> inscriptions() { return inscriptions; }
    public Depot<Verger> vergers() { return vergers; }
    public Depot<AlerteVerger> alertes() { return alertes; }
    public Depot<Notification> notifications() { return notifications; }
    public Depot<CampagneRecolte> campagnes() { return campagnes; }
    public Depot<Recolte> recoltes() { return recoltes; }
    public Depot<Tournee> tournees() { return tournees; }
    public Depot<Reception> receptions() { return receptions; }
    public Depot<Ressource> ressources() { return ressources; }
    public Depot<Approvisionnement> approvisionnements() { return approvisionnements; }
    public Depot<Pressoir> pressoirs() { return pressoirs; }
    public Depot<DocumentXML> documents() { return documents; }
    public Depot<Parametres> parametres() { return parametres; }
}
