package tn.oliveconnect.collectes;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import tn.oliveconnect.alertes.PasserelleNotification;
import tn.oliveconnect.comptes.GestionnaireComptes;
import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.donnees.Depots;
import tn.oliveconnect.donnees.Identifiants;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.metier.Horloge;
import tn.oliveconnect.vergers.GestionnaireVergers;
import tn.oliveconnect.vergers.SourceMesure;
import tn.oliveconnect.vergers.Verger;

/**
 * Contrôle GestionnaireRecoltes (2.3), composant « Collectes » (3.2) :
 * UC05 « Déclarer une récolte » et ses spécialisations UC27 (planifiée) et UC28 (urgente) — écran E07 ;
 * UC06 « Gérer sa collecte prévue » (E08) ; UC08 « Suivre l'avancement » (E10) ; UC10 « Valider une demande » (E12).
 */
@ApplicationScoped
public class GestionnaireRecoltes {

    /** Messages de la maquette E07, E08, E12 (étape 1.4). */
    static final String RECOLTE_DEJA_EN_COURS = "Une récolte est déjà en cours pour ce verger";
    static final String MOTIF_URGENCE_OBLIGATOIRE = "Motif d'urgence obligatoire";
    static final String DATE_INVALIDE = "Date souhaitée invalide";
    static final String TOURNEE_DEMARREE = "Tournée démarrée : modification impossible";
    static final String MOTIF_OBLIGATOIRE = "Motif obligatoire";
    static final String DEMANDE_ANNULEE = "Demande annulée par l'agriculteur";

    @Inject
    Depots depots;
    @Inject
    GestionnaireVergers vergers;
    @Inject
    PasserelleNotification passerelle;

    public GestionnaireRecoltes() {
    }

    public GestionnaireRecoltes(Depots depots, GestionnaireVergers vergers, PasserelleNotification passerelle) {
        this.depots = depots;
        this.vergers = vergers;
        this.passerelle = passerelle;
    }

    // ---------------------------------------------------------------------------------------- UC05 / 27 / 28

    /** preparerDeclaration(idAgriculteur) : ses vergers et leur maturité (A1 : liste vide -> proposer UC04). */
    public List<Verger> preparerDeclaration(String idAgriculteur) {
        return vergers.rechercherParProprietaire(idAgriculteur);
    }

    /** Recolte.existeRecolteActive(idVerger) : RG05.1 une seule demande de récolte active par verger. */
    public boolean existeRecolteActive(String idVerger) {
        return depots.recoltes().existe(r -> r.getIdVerger().equals(idVerger) && active(r));
    }

    static boolean active(Recolte r) {
        return (r.getStatutDemande() == StatutDemande.EN_ATTENTE_VALIDATION
                || r.getStatutDemande() == StatutDemande.VALIDEE) && r.getStatut() != StatutRecolte.TERMINEE;
    }

    /**
     * declarerRecolte(declaration) — séquence UC05 : existeRecolteActive, getCampagneEnCours, Recolte.creer
     * (statut EN_ATTENTE_VALIDATION, RG05.4) ; urgente : Notification au Responsable de collecte (UC28).
     */
    public Recolte declarerRecolte(DeclarationRecolte d, String idAgriculteur) {
        Verger v = vergers.sonVerger(d.getIdVerger(), idAgriculteur);
        boolean urgente = d.getType() == TypeDeclaration.URGENTE;
        if (d.getQuantiteEstimee() == null || d.getQuantiteEstimee().signum() <= 0) {
            throw ErreurMetier.invalide("Quantité invalide");
        }
        if (urgente && !Horloge.renseigne(d.getMotifUrgence())) {
            throw ErreurMetier.invalide(MOTIF_URGENCE_OBLIGATOIRE);
        }
        if (d.getDateSouhaitee().isBefore(Horloge.aujourdhui())) {
            throw ErreurMetier.invalide(DATE_INVALIDE);
        }
        if (existeRecolteActive(v.getId())) {
            throw ErreurMetier.conflit(RECOLTE_DEJA_EN_COURS);
        }
        CampagneRecolte campagne = getCampagneEnCours();
        Recolte r = new Recolte();
        r.setId(Identifiants.nouveau("r"));
        r.setIdVerger(v.getId());
        r.setNomVerger(v.getNom());
        r.setIdAgriculteur(idAgriculteur);
        depots.utilisateurs().lire(idAgriculteur).ifPresent(u -> r.setNomAgriculteur(GestionnaireComptes.nomComplet(u)));
        r.setCampagne(campagne.getAnnee());
        r.setDateDeclaration(Horloge.maintenant());
        r.setDateSouhaitee(d.getDateSouhaitee());
        r.setQuantiteEstimee(d.getQuantiteEstimee());
        r.setType(d.getType());
        r.setStatut(urgente ? StatutRecolte.URGENTE : StatutRecolte.PLANIFIEE);
        r.setStatutDemande(StatutDemande.EN_ATTENTE_VALIDATION);
        if (urgente) {
            r.setMotifUrgence(d.getMotifUrgence().trim());
            r.setNiveauMaturiteConstate(d.getNiveauMaturite());
        }
        r.getEvenement().add(Horloge.evenement("Demande déclarée (" + (urgente ? "urgente" : "planifiée")
                + ") : en attente de validation"));
        depots.recoltes().enregistrer(r);
        if (urgente) {
            if (d.getNiveauMaturite() != null) {
                // Maturité constatée par l'agriculteur (SourceMesure.AGRICULTEUR)
                vergers.enregistrerDonnees(v.getId(), null,
                        GestionnaireVergers.mesure(d.getNiveauMaturite(), SourceMesure.AGRICULTEUR));
            }
            passerelle.diffuserAuProfil(Profil.RESPONSABLE_COLLECTE, "Demande de récolte urgente",
                    "Verger « " + v.getNom() + " » : " + r.getMotifUrgence(), "/collecte/demandes");
        }
        return r;
    }

    /**
     * CampagneRecolte.getCampagneEnCours() : la campagne dont la période contient aujourd'hui.
     * [D] À défaut, une campagne de l'année est ouverte à la date du jour.
     */
    public CampagneRecolte getCampagneEnCours() {
        LocalDate j = Horloge.aujourdhui();
        return depots.campagnes().tous().stream()
                .filter(c -> !c.getDateDebut().isAfter(j) && (c.getDateFin() == null || !c.getDateFin().isBefore(j)))
                .max(Comparator.comparing(CampagneRecolte::getDateDebut))
                .orElseGet(() -> {
                    CampagneRecolte c = new CampagneRecolte();
                    c.setAnnee(j.getYear());
                    c.setDateDebut(j);
                    return depots.campagnes().enregistrer(c);
                });
    }

    // ---------------------------------------------------------------------------------------- UC06 / UC08

    /** UC08 : toutes les récoltes de l'agriculteur avec la tournée qui les collecte. */
    public CollectesPrevues mesRecoltes(String idAgriculteur, boolean prevuesSeulement) {
        CollectesPrevues c = new CollectesPrevues();
        depots.recoltes().filtrer(r -> r.getIdAgriculteur().equals(idAgriculteur)
                        && (!prevuesSeulement || active(r))).stream()
                .sorted(Comparator.comparing(Recolte::getDateDeclaration).reversed())
                .forEach(r -> {
                    CollectesPrevues.Collecte x = new CollectesPrevues.Collecte();
                    x.setRecolte(r);
                    tournee(r).ifPresent(t -> {
                        x.setDateTournee(t.getDate());
                        x.setStatutTournee(t.getStatut());
                        x.setAvancement(t.getAvancement());
                        x.setChef(t.getNomChef());
                        x.setPressoir(t.getNomPressoir());
                    });
                    c.getCollecte().add(x);
                });
        return c;
    }

    /**
     * UC06 A1 : nouvelle date souhaitée ou quantité ; RG06.1 seulement avant le démarrage de la tournée ;
     * RG06.2 [H] la collecte est renvoyée au Responsable de collecte pour replanification.
     */
    public Recolte modifierCollecte(String idRecolte, ModificationCollecte m, String idAgriculteur) {
        Recolte r = saRecolteActive(idRecolte, idAgriculteur);
        verifierNonDemarree(r);
        if (m.getDateSouhaitee() == null && m.getQuantiteEstimee() == null) {
            throw ErreurMetier.invalide("Saisissez une nouvelle date ou une nouvelle quantité");
        }
        if (m.getDateSouhaitee() != null) {
            if (m.getDateSouhaitee().isBefore(Horloge.aujourdhui())) {
                throw ErreurMetier.invalide(DATE_INVALIDE);
            }
            r.setDateSouhaitee(m.getDateSouhaitee());
        }
        if (m.getQuantiteEstimee() != null) {
            r.setQuantiteEstimee(m.getQuantiteEstimee());
        }
        boolean retireeDeTournee = retirerDeTournee(r);
        r.getEvenement().add(Horloge.evenement("Collecte modifiée par l'agriculteur"
                + (retireeDeTournee ? " : retirée de la tournée, à replanifier" : "")));
        depots.recoltes().enregistrer(r);
        passerelle.diffuserAuProfil(Profil.RESPONSABLE_COLLECTE, "Collecte modifiée",
                "Verger « " + r.getNomVerger() + " » : date souhaitée " + Horloge.jour(r.getDateSouhaitee()) + ", quantité "
                        + r.getQuantiteEstimee() + " kg" + (retireeDeTournee ? " (à replanifier)" : ""),
                "/collecte/tournees");
        return r;
    }

    /** UC06 A2 : annuler la collecte (avant démarrage) ; le verger est retiré de la tournée. */
    public Recolte annulerCollecte(String idRecolte, String idAgriculteur) {
        Recolte r = saRecolteActive(idRecolte, idAgriculteur);
        verifierNonDemarree(r);
        retirerDeTournee(r);
        r.setStatutDemande(StatutDemande.ANNULEE);
        r.getEvenement().add(Horloge.evenement("Collecte annulée par l'agriculteur"));
        depots.recoltes().enregistrer(r);
        passerelle.diffuserAuProfil(Profil.RESPONSABLE_COLLECTE, "Collecte annulée",
                "Verger « " + r.getNomVerger() + " » : la collecte a été annulée par l'agriculteur",
                "/collecte/demandes");
        return r;
    }

    private Recolte saRecolteActive(String idRecolte, String idAgriculteur) {
        Recolte r = depots.recoltes().exiger(idRecolte, "Récolte introuvable");
        if (!r.getIdAgriculteur().equals(idAgriculteur)) {
            throw ErreurMetier.interdit();
        }
        if (!active(r)) {
            throw ErreurMetier.conflit("Cette collecte n'est plus modifiable");
        }
        return r;
    }

    private void verifierNonDemarree(Recolte r) {
        if (tournee(r).filter(t -> t.getStatut() != StatutTournee.PLANIFIEE).isPresent()) {
            throw ErreurMetier.conflit(TOURNEE_DEMARREE);
        }
    }

    /** Retire la récolte de sa tournée planifiée (affectation marquée annulée : la tournée garde son historique). */
    private boolean retirerDeTournee(Recolte r) {
        Optional<Tournee> t = tournee(r);
        if (t.isEmpty()) {
            return false;
        }
        Tournee tour = t.get();
        tour.getAffectation().stream().filter(a -> a.getIdRecolte().equals(r.getId()))
                .forEach(a -> a.setAnnulee(true));
        tour.setQuantiteEstimee(GestionnaireTournees.quantiteEstimee(tour));
        tour.getEvenement().add(Horloge.evenement("Verger « " + r.getNomVerger() + " » retiré par l'agriculteur"));
        depots.tournees().enregistrer(tour);
        passerelle.diffuser(tour.getIdChef(), "Tournée modifiée", "Le verger « " + r.getNomVerger()
                + " » est retiré de la tournée du " + Horloge.jour(tour.getDate()), "/collecte/terrain");
        r.setIdTournee(null);
        return true;
    }

    private Optional<Tournee> tournee(Recolte r) {
        return r.getIdTournee() == null ? Optional.empty() : depots.tournees().lire(r.getIdTournee());
    }

    // ---------------------------------------------------------------------------------------------- UC10

    /** UC10 étape 2 : demandes en attente, les urgentes en premier (RG10.2), puis par date souhaitée (RG27.2). */
    public List<Recolte> demandesAValider(boolean urgentesSeulement) {
        return depots.recoltes().filtrer(r -> r.getStatutDemande() == StatutDemande.EN_ATTENTE_VALIDATION
                        && (!urgentesSeulement || r.getType() == TypeDeclaration.URGENTE)).stream()
                .sorted(ordrePriorite()).toList();
    }

    /** RG28.2 / RG10.2 / RG11.3 [H] : urgentes d'abord, puis date souhaitée. */
    static Comparator<Recolte> ordrePriorite() {
        return Comparator.comparing((Recolte r) -> r.getType() != TypeDeclaration.URGENTE)
                .thenComparing(Recolte::getDateSouhaitee);
    }

    /** UC10 étape 4 : détail (verger, type, date, quantité, maturité et météo). E1 : demande annulée entre-temps. */
    public DetailDemande detail(String idRecolte) {
        Recolte r = depots.recoltes().exiger(idRecolte, "Demande introuvable");
        if (r.getStatutDemande() == StatutDemande.ANNULEE) {
            throw ErreurMetier.conflit(DEMANDE_ANNULEE);
        }
        DetailDemande d = new DetailDemande();
        d.setRecolte(r);
        vergers.verger(r.getIdVerger()).ifPresent(v -> {
            d.setSuperficie(v.getSuperficie());
            d.setNiveauMaturite(v.getNiveauMaturite());
            GestionnaireVergers.dernierReleve(v).ifPresent(d::setReleveMeteo);
        });
        return d;
    }

    /** UC10 étapes 5-6 : demande « Validée », agriculteur notifié. */
    public Recolte valider(String idRecolte, String responsable) {
        Recolte r = enAttente(idRecolte);
        r.setStatutDemande(StatutDemande.VALIDEE);
        r.getEvenement().add(Horloge.evenement("Demande validée par " + responsable + " : à planifier"));
        depots.recoltes().enregistrer(r);
        passerelle.diffuser(r.getIdAgriculteur(), "Demande de récolte validée",
                "Votre demande pour le verger « " + r.getNomVerger() + " » est validée ; la collecte sera planifiée.",
                "/agriculteur/suivi");
        return r;
    }

    /** UC10 A1 : refus avec motif (RG10.1), agriculteur notifié. */
    public Recolte refuser(String idRecolte, String motif, String responsable) {
        if (!Horloge.renseigne(motif)) {
            throw ErreurMetier.invalide(MOTIF_OBLIGATOIRE);
        }
        Recolte r = enAttente(idRecolte);
        r.setStatutDemande(StatutDemande.REFUSEE);
        r.setMotifRefus(motif.trim());
        r.getEvenement().add(Horloge.evenement("Demande refusée par " + responsable + " : " + motif.trim()));
        depots.recoltes().enregistrer(r);
        passerelle.diffuser(r.getIdAgriculteur(), "Demande de récolte refusée",
                "Votre demande pour le verger « " + r.getNomVerger() + " » est refusée : " + r.getMotifRefus(),
                "/agriculteur/suivi");
        return r;
    }

    private Recolte enAttente(String idRecolte) {
        Recolte r = depots.recoltes().exiger(idRecolte, "Demande introuvable");
        if (r.getStatutDemande() == StatutDemande.ANNULEE) {
            throw ErreurMetier.conflit(DEMANDE_ANNULEE);
        }
        if (r.getStatutDemande() != StatutDemande.EN_ATTENTE_VALIDATION) {
            throw ErreurMetier.conflit("Demande déjà traitée");
        }
        return r;
    }
}
