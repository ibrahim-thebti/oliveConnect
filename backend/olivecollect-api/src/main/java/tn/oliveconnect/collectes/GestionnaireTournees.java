package tn.oliveconnect.collectes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import tn.oliveconnect.alertes.PasserelleNotification;
import tn.oliveconnect.comptes.GestionnaireComptes;
import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.comptes.Utilisateur;
import tn.oliveconnect.donnees.Depots;
import tn.oliveconnect.donnees.Identifiants;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.metier.Horloge;
import tn.oliveconnect.pressoirs.GestionnairePressoirs;
import tn.oliveconnect.pressoirs.Pressoir;
import tn.oliveconnect.ressources.Benne;
import tn.oliveconnect.ressources.GestionnaireRessources;
import tn.oliveconnect.ressources.OuvrierSaisonnier;
import tn.oliveconnect.ressources.Ressource;
import tn.oliveconnect.ressources.Tracteur;
import tn.oliveconnect.vergers.Verger;

/**
 * Contrôle GestionnaireTournees (2.3), composant « Collectes » (3.2) :
 * UC11 « Planifier une tournée de collecte » (E13) et UC14 « Mettre à jour l'avancement d'une tournée » (E16).
 */
@ApplicationScoped
public class GestionnaireTournees {

    static final String CAPACITE_INSUFFISANTE = "Capacité du pressoir insuffisante";
    static final String RESSOURCES_INSUFFISANTES = "Ressources insuffisantes à cette date";
    static final String QUANTITE_INVALIDE = "Quantité invalide";

    @Inject
    Depots depots;
    @Inject
    GestionnaireComptes comptes;
    @Inject
    GestionnairePressoirs pressoirs;
    @Inject
    GestionnaireRessources ressources;
    @Inject
    PasserelleNotification passerelle;

    public GestionnaireTournees() {
    }

    public GestionnaireTournees(Depots depots, GestionnaireComptes comptes, GestionnairePressoirs pressoirs,
            GestionnaireRessources ressources, PasserelleNotification passerelle) {
        this.depots = depots;
        this.comptes = comptes;
        this.pressoirs = pressoirs;
        this.ressources = ressources;
        this.passerelle = passerelle;
    }

    // ---------------------------------------------------------------------------------------------- UC11

    /**
     * preparerPlanification(out capacites) : Recolte.rechercherValidees(tri par maturité et urgence) — demandes
     * validées non encore planifiées — et Pressoir.getCapacitesDisponibles() ; chefs d'équipe désignables.
     */
    public PreparationPlanification preparerPlanification(LocalDate date) {
        LocalDate jour = date == null ? Horloge.aujourdhui() : date;
        PreparationPlanification p = new PreparationPlanification();
        Map<String, Verger> vergers = depots.vergers().tous().stream()
                .collect(Collectors.toMap(Verger::getId, Function.identity()));
        // RG11.3 [H] urgentes d'abord, puis maturité décroissante, puis date souhaitée
        Comparator<Recolte> ordre = Comparator.comparing((Recolte r) -> r.getType() != TypeDeclaration.URGENTE)
                .thenComparing(r -> -maturite(vergers.get(r.getIdVerger())))
                .thenComparing(Recolte::getDateSouhaitee);
        depots.recoltes().filtrer(r -> r.getStatutDemande() == StatutDemande.VALIDEE && r.getIdTournee() == null
                && r.getStatut() != StatutRecolte.TERMINEE).stream().sorted(ordre).forEach(p.getRecolte()::add);
        for (Pressoir x : pressoirs.pressoirs(jour)) {
            CapaciteDisponible c = new CapaciteDisponible();
            c.setIdPressoir(x.getId());
            c.setNom(x.getNom());
            c.setCapacite(x.getCapaciteDisponible() == null ? BigDecimal.ZERO : x.getCapaciteDisponible());
            p.getPressoir().add(c);
        }
        for (Utilisateur u : comptes.comptesActifs(Profil.CHEF_EQUIPE)) {
            Personne c = new Personne();
            c.setId(u.getId());
            c.setNom(GestionnaireComptes.nomComplet(u));
            p.getChef().add(c);
        }
        return p;
    }

    private static int maturite(Verger v) {
        return v == null || v.getNiveauMaturite() == null ? 0 : v.getNiveauMaturite();
    }

    /**
     * evaluer(date, demandes) : quantité estimée, capacité du pressoir choisi et ressources disponibles à la date
     * (GestionnaireRessources.ressourcesDisponibles) — étape 4 de UC11.
     */
    public BilanTournee evaluer(PlanificationTournee p) {
        List<Recolte> demandes = demandes(p.getIdDemande());
        BigDecimal quantite = demandes.stream().map(Recolte::getQuantiteEstimee).reduce(BigDecimal.ZERO, BigDecimal::add);
        BilanTournee b = new BilanTournee();
        b.setQuantiteEstimee(quantite);
        b.setCapaciteSuffisante(true);
        if (p.getIdPressoir() != null) {
            Pressoir pr = pressoirs.pressoir(p.getIdPressoir());
            BigDecimal cap = pressoirs.capaciteDisponible(pr, p.getDate(), null, depots.tournees().tous());
            b.setCapacitePressoir(cap);
            b.setCapaciteSuffisante(cap != null && cap.compareTo(quantite) >= 0);
            if (!b.isCapaciteSuffisante()) {
                b.getMessage().add(CAPACITE_INSUFFISANTE);
            }
        }
        List<Ressource> dispo = ressources.ressourcesDisponibles(p.getDate(), null);
        b.setOuvriers((int) dispo.stream().filter(r -> r instanceof OuvrierSaisonnier).count());
        b.setTracteurs((int) dispo.stream().filter(r -> r instanceof Tracteur).count());
        b.setBennes((int) dispo.stream().filter(r -> r instanceof Benne).count());
        b.setCapaciteBennes(GestionnaireRessources.capaciteBennes(dispo));
        List<String> manques = GestionnaireRessources.manques(dispo, quantite);
        b.setRessourcesSuffisantes(manques.isEmpty());
        if (!manques.isEmpty()) {
            b.getMessage().add(RESSOURCES_INSUFFISANTES + " : " + String.join(", ", manques));
        }
        return b;
    }

    /**
     * planifierTournee(date, demandes, chef, pressoir) — séquence UC11 : Pressoir.verifierCapacite,
     * GestionnaireRessources.verifierDisponibilites, Tournee.creer(PLANIFIEE), Affectation.creer par demande,
     * notification des agriculteurs, du Responsable logistique et du chef d'équipe.
     */
    public Tournee planifierTournee(PlanificationTournee p) {
        if (p.getDate() == null || p.getDate().isBefore(Horloge.aujourdhui())) {
            throw ErreurMetier.invalide("Date de la tournée invalide");
        }
        if (p.getIdDemande().isEmpty()) {
            throw ErreurMetier.invalide("Sélectionnez au moins un verger"); // RG11.1
        }
        if (p.getIdChef() == null) {
            throw ErreurMetier.invalide("Chef d'équipe obligatoire");
        }
        if (p.getIdPressoir() == null) {
            throw ErreurMetier.invalide("Pressoir obligatoire");
        }
        Utilisateur chef = comptes.compte(p.getIdChef())
                .filter(u -> u.getProfil() == Profil.CHEF_EQUIPE && u.isActif())
                .orElseThrow(() -> ErreurMetier.invalide("Chef d'équipe invalide"));
        Pressoir pressoir = pressoirs.pressoir(p.getIdPressoir());
        List<Recolte> demandes = demandes(p.getIdDemande());
        for (Recolte r : demandes) {
            if (r.getStatutDemande() != StatutDemande.VALIDEE || r.getIdTournee() != null) {
                // RG11.2 : un verger figure dans une seule tournée active
                throw ErreurMetier.conflit("Verger « " + r.getNomVerger() + " » déjà planifié ou demande non validée");
            }
        }
        BilanTournee bilan = evaluer(p);
        if (!bilan.isCapaciteSuffisante()) {
            throw new ErreurMetier(ErreurMetier.Nature.CONFLIT, CAPACITE_INSUFFISANTE,
                    alternatives(p.getDate(), bilan.getQuantiteEstimee(), pressoir));
        }
        if (!bilan.isRessourcesSuffisantes()) {
            throw new ErreurMetier(ErreurMetier.Nature.CONFLIT, RESSOURCES_INSUFFISANTES, bilan.getMessage());
        }
        Tournee t = new Tournee();
        t.setId(Identifiants.nouveau("t"));
        t.setDate(p.getDate());
        t.setStatut(StatutTournee.PLANIFIEE);
        t.setAvancement(0);
        t.setIdChef(chef.getId());
        t.setNomChef(GestionnaireComptes.nomComplet(chef));
        t.setIdPressoir(pressoir.getId());
        t.setNomPressoir(pressoir.getNom());
        t.setAffectationsValidees(false);
        for (Recolte r : demandes) {
            Affectation a = new Affectation();
            a.setIdRecolte(r.getId());
            a.setIdVerger(r.getIdVerger());
            a.setNomVerger(r.getNomVerger());
            a.setIdAgriculteur(r.getIdAgriculteur());
            a.setQuantiteEstimee(r.getQuantiteEstimee());
            a.setStatutVerger(r.getStatut());
            t.getAffectation().add(a);
        }
        t.setQuantiteEstimee(quantiteEstimee(t));
        t.getEvenement().add(Horloge.evenement("Tournée planifiée"));
        depots.tournees().enregistrer(t);
        for (Recolte r : demandes) {
            r.setIdTournee(t.getId());
            r.getEvenement().add(Horloge.evenement("Collecte planifiée le " + Horloge.jour(t.getDate()) + " (tournée " + t.getId() + ")"));
            depots.recoltes().enregistrer(r);
        }
        passerelle.diffuser(demandes.stream().map(Recolte::getIdAgriculteur).toList(), "Collecte planifiée",
                "Une collecte est prévue dans votre verger le " + Horloge.jour(t.getDate()) + " (pressoir " + t.getNomPressoir() + ").",
                "/agriculteur/collectes");
        passerelle.diffuserAuProfil(Profil.RESPONSABLE_LOGISTIQUE, "Nouvelle tournée planifiée",
                "Tournée du " + Horloge.jour(t.getDate()) + " : " + t.getAffectation().size() + " verger(s), "
                        + t.getQuantiteEstimee().stripTrailingZeros().toPlainString() + " kg estimés. Ressources à affecter.",
                "/logistique/affectations");
        passerelle.diffuser(chef.getId(), "Tournée à piloter", "Vous pilotez la tournée du " + Horloge.jour(t.getDate()) + ".",
                "/collecte/terrain");
        return t;
    }

    /** UC11 E1 : autre pressoir (même date) ou autre date (même pressoir, 14 jours) avec une capacité suffisante. */
    private List<String> alternatives(LocalDate date, BigDecimal quantite, Pressoir choisi) {
        List<String> a = new ArrayList<>();
        List<Tournee> tournees = depots.tournees().tous();
        for (Pressoir x : depots.pressoirs().tous()) {
            BigDecimal c = pressoirs.capaciteDisponible(x, date, null, tournees);
            if (!x.getId().equals(choisi.getId()) && c != null && c.compareTo(quantite) >= 0) {
                a.add("Autre pressoir : " + x.getNom() + " (" + c.stripTrailingZeros().toPlainString() + " kg disponibles)");
            }
        }
        for (int i = 1; i <= 14; i++) {
            LocalDate d = date.plusDays(i);
            BigDecimal c = pressoirs.capaciteDisponible(choisi, d, null, tournees);
            if (c != null && c.compareTo(quantite) >= 0) {
                a.add("Autre date : " + d + " (" + choisi.getNom() + ")");
                break;
            }
        }
        if (a.isEmpty()) {
            a.add("Retirez des vergers de la tournée");
        }
        return a;
    }

    private List<Recolte> demandes(List<String> ids) {
        return new LinkedHashSet<>(ids).stream()
                .map(id -> depots.recoltes().exiger(id, "Demande introuvable : " + id)).toList();
    }

    /** /quantiteEstimee : somme des affectations non annulées. */
    public static BigDecimal quantiteEstimee(Tournee t) {
        return t.getAffectation().stream().filter(a -> !Boolean.TRUE.equals(a.isAnnulee()))
                .map(Affectation::getQuantiteEstimee).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ---------------------------------------------------------------------------------------- UC14 / UC17

    public Tournee tournee(String id) {
        return depots.tournees().exiger(id, "Tournée introuvable");
    }

    /** Tournées (toutes, ou d'un statut), par date. */
    public List<Tournee> tournees(StatutTournee statut) {
        return depots.tournees().filtrer(t -> statut == null || t.getStatut() == statut, Tournee::getDate);
    }

    /** UC14 étape 1 : tournées du chef d'équipe non terminées (celles du jour d'abord). */
    public List<Tournee> mesTournees(String idChef) {
        return depots.tournees().filtrer(t -> t.getIdChef().equals(idChef) && t.getStatut() != StatutTournee.TERMINEE,
                Tournee::getDate);
    }

    /** UC14 étapes 3-4 : tournée « En cours », agriculteurs notifiés ; RG14.2 bloque les modifications (UC06). */
    public Tournee demarrer(String idTournee, String idChef) {
        Tournee t = saTournee(idTournee, idChef);
        if (t.getStatut() != StatutTournee.PLANIFIEE) {
            throw ErreurMetier.conflit("Tournée déjà démarrée");
        }
        if (!t.isAffectationsValidees()) {
            // [H] la tournée part avec les ressources validées par la logistique (UC16 précède UC14)
            throw ErreurMetier.conflit("Ressources non encore affectées par la logistique");
        }
        t.setStatut(StatutTournee.EN_COURS);
        t.getEvenement().add(Horloge.evenement("Tournée démarrée"));
        depots.tournees().enregistrer(t);
        for (Affectation a : actives(t)) {
            depots.recoltes().lire(a.getIdRecolte()).ifPresent(r -> {
                r.setStatut(StatutRecolte.EN_COURS);
                r.getEvenement().add(Horloge.evenement("Collecte en cours"));
                depots.recoltes().enregistrer(r);
            });
        }
        passerelle.diffuser(actives(t).stream().map(Affectation::getIdAgriculteur).toList(), "Tournée démarrée",
                "La collecte de votre verger a commencé (tournée du " + Horloge.jour(t.getDate()) + ").", "/agriculteur/suivi");
        return t;
    }

    /**
     * UC14 étapes 5-6 : quantité récoltée, benne utilisée, statut du verger ; avancement (%) mis à jour.
     * RG14.1 [H] quantité >= 0 et charge de la benne <= sa capacité (E1 « Quantité invalide »).
     */
    public Tournee saisirAvancement(String idTournee, SaisieAvancement s, String idChef) {
        Tournee t = saTournee(idTournee, idChef);
        if (t.getStatut() != StatutTournee.EN_COURS) {
            throw ErreurMetier.conflit("Démarrez la tournée avant de saisir l'avancement");
        }
        Affectation a = actives(t).stream().filter(x -> x.getIdRecolte().equals(s.getIdRecolte())).findFirst()
                .orElseThrow(() -> ErreurMetier.invalide("Verger absent de la tournée"));
        if (!t.getRessource().contains(s.getIdBenne())
                || !(depots.ressources().lire(s.getIdBenne()).orElse(null) instanceof Benne benne)) {
            throw ErreurMetier.invalide("Benne non affectée à la tournée");
        }
        BigDecimal charge = GestionnaireRessources.chargeBenne(t, benne.getCode(), a.getIdRecolte())
                .add(s.getQuantiteRecoltee());
        if (s.getQuantiteRecoltee().signum() < 0 || charge.compareTo(benne.getCapacite()) > 0) {
            throw ErreurMetier.invalide(QUANTITE_INVALIDE);
        }
        a.setQuantiteRecoltee(s.getQuantiteRecoltee());
        a.setIdBenne(benne.getCode());
        a.setStatutVerger(s.getStatutVerger());
        t.setAvancement(avancement(t));
        depots.tournees().enregistrer(t);
        depots.recoltes().lire(a.getIdRecolte()).ifPresent(r -> {
            r.setQuantiteRecoltee(s.getQuantiteRecoltee());
            if (r.getStatut() != s.getStatutVerger()) {
                r.getEvenement().add(Horloge.evenement("Statut du verger : " + s.getStatutVerger()
                        + ", " + s.getQuantiteRecoltee().stripTrailingZeros().toPlainString() + " kg récoltés"));
            }
            r.setStatut(s.getStatutVerger());
            depots.recoltes().enregistrer(r);
        });
        return t;
    }

    /** Avancement (%) : part des vergers dont la récolte est terminée. */
    static int avancement(Tournee t) {
        List<Affectation> act = actives(t);
        if (act.isEmpty()) {
            return 0;
        }
        long finis = act.stream().filter(a -> a.getStatutVerger() == StatutRecolte.TERMINEE).count();
        return (int) Math.round(finis * 100.0 / act.size());
    }

    /** UC14 A1 : incident terrain enregistré, Responsable de collecte informé. */
    public Tournee signalerIncident(String idTournee, String texte, String idChef) {
        if (!Horloge.renseigne(texte)) {
            throw ErreurMetier.invalide("Observation obligatoire");
        }
        Tournee t = saTournee(idTournee, idChef);
        t.getIncident().add(Horloge.evenement(texte.trim()));
        depots.tournees().enregistrer(t);
        passerelle.diffuserAuProfil(Profil.RESPONSABLE_COLLECTE, "Incident terrain",
                "Tournée du " + Horloge.jour(t.getDate()) + " (" + t.getNomChef() + ") : " + texte.trim(), "/collecte/tournees");
        return t;
    }

    /** UC14 étapes 7-8 : tournée « Terminée » ; les récoltes collectées passent « Terminée ». */
    public Tournee terminer(String idTournee, String idChef) {
        Tournee t = saTournee(idTournee, idChef);
        if (t.getStatut() != StatutTournee.EN_COURS) {
            throw ErreurMetier.conflit("Seule une tournée en cours peut être terminée");
        }
        t.setStatut(StatutTournee.TERMINEE);
        for (Affectation a : actives(t)) {
            a.setStatutVerger(StatutRecolte.TERMINEE);
            depots.recoltes().lire(a.getIdRecolte()).ifPresent(r -> {
                r.setStatut(StatutRecolte.TERMINEE);
                r.getEvenement().add(Horloge.evenement("Collecte terminée : "
                        + Horloge.zeroSiNul(a.getQuantiteRecoltee()).stripTrailingZeros().toPlainString() + " kg"));
                depots.recoltes().enregistrer(r);
            });
        }
        t.setAvancement(100);
        t.getEvenement().add(Horloge.evenement("Tournée terminée"));
        return depots.tournees().enregistrer(t);
    }

    private Tournee saTournee(String idTournee, String idChef) {
        Tournee t = tournee(idTournee);
        if (idChef != null && !t.getIdChef().equals(idChef)) {
            throw ErreurMetier.interdit();
        }
        return t;
    }

    static List<Affectation> actives(Tournee t) {
        return t.getAffectation().stream().filter(a -> !Boolean.TRUE.equals(a.isAnnulee())).toList();
    }

    /** Destinataires uniques (agriculteurs d'une tournée). */
    static Set<String> agriculteurs(Tournee t) {
        return actives(t).stream().map(Affectation::getIdAgriculteur).filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
