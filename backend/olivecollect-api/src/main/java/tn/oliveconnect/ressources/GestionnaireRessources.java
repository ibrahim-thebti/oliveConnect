package tn.oliveconnect.ressources;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import tn.oliveconnect.alertes.PasserelleNotification;
import tn.oliveconnect.collectes.Affectation;
import tn.oliveconnect.collectes.StatutTournee;
import tn.oliveconnect.collectes.Tournee;
import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.donnees.Depots;
import tn.oliveconnect.donnees.Identifiants;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.metier.Horloge;

/**
 * Contrôle GestionnaireRessources (2.3), composant « Ressources » (3.2) : UC15 « Gérer les ressources » (E17),
 * UC16 « Affecter les ressources à une tournée » (E18), UC17 « Consulter le calendrier des tournées » (E19),
 * UC18 « Gérer les approvisionnements en matériel » (E20) ; disponibilités pour la planification (UC11).
 */
@ApplicationScoped
public class GestionnaireRessources {

    static final String IDENTIFIANT_UTILISE = "Identifiant déjà utilisé";
    static final String CONFLIT = "Conflit : ressource déjà affectée";
    static final String CAPACITE_INSUFFISANTE = "Capacité des bennes insuffisante";
    static final String QUANTITE_INVALIDE = "Quantité invalide";

    @Inject
    Depots depots;
    @Inject
    PasserelleNotification passerelle;

    public GestionnaireRessources() {
    }

    public GestionnaireRessources(Depots depots, PasserelleNotification passerelle) {
        this.depots = depots;
        this.passerelle = passerelle;
    }

    // ---------------------------------------------------------------------------------------------- UC15

    /** UC15 étape 2 : ressources par type avec leur disponibilité (null : tous les types). */
    public List<Ressource> ressources(TypeRessource type) {
        return depots.ressources().tous().stream()
                .filter(r -> type == null || type(r) == type)
                .sorted(Comparator.comparing((Ressource r) -> type(r).ordinal()).thenComparing(Ressource::getCode))
                .toList();
    }

    public Ressource ressource(String code) {
        return depots.ressources().exiger(code, "Ressource introuvable");
    }

    /** UC15 étapes 3-4 : E1 « Identifiant déjà utilisé » ; RG15.2 capacité de benne > 0 (XSD). */
    public Ressource ajouter(Ressource r) {
        if (depots.ressources().lire(r.getCode()).isPresent()) {
            throw ErreurMetier.conflit(IDENTIFIANT_UTILISE);
        }
        controler(r);
        r.getIndisponibilite().clear();
        return depots.ressources().enregistrer(r);
    }

    /** UC15 A1 : modifier les caractéristiques (le type ne change pas, RG15.1 ; les indisponibilités restent). */
    public Ressource modifier(String code, Ressource r) {
        Ressource actuelle = ressource(code);
        if (type(actuelle) != type(r)) {
            throw ErreurMetier.invalide("Le type d'une ressource ne peut pas changer");
        }
        controler(r);
        r.setCode(code);
        r.getIndisponibilite().clear();
        r.getIndisponibilite().addAll(actuelle.getIndisponibilite());
        return depots.ressources().enregistrer(r);
    }

    /** UC15 A2 : indisponibilité sur une période ; signale les tournées impactées (RG15.3). */
    public TourneesImpactees declarerIndisponible(String code, Periode p) {
        if (p.getFin().isBefore(p.getDebut())) {
            throw ErreurMetier.invalide("Période invalide : la fin précède le début");
        }
        Ressource r = ressource(code);
        r.getIndisponibilite().add(p);
        depots.ressources().enregistrer(r);
        TourneesImpactees t = new TourneesImpactees();
        depots.tournees().filtrer(x -> x.getStatut() != StatutTournee.TERMINEE && x.getRessource().contains(code)
                        && !x.getDate().isBefore(p.getDebut()) && !x.getDate().isAfter(p.getFin()))
                .forEach(x -> t.getIdTournee().add(x.getId()));
        t.setMessage(t.getIdTournee().isEmpty() ? "Ressource enregistrée"
                : "Tournées impactées : " + String.join(", ", t.getIdTournee()));
        if (!t.getIdTournee().isEmpty()) {
            passerelle.diffuserAuProfil(Profil.RESPONSABLE_COLLECTE, "Ressource indisponible",
                    libelle(r) + " indisponible du " + p.getDebut() + " au " + p.getFin() + " : "
                            + t.getMessage(), "/logistique/affectations");
        }
        return t;
    }

    private static void controler(Ressource r) {
        if (r instanceof Benne b && (b.getCapacite() == null || b.getCapacite().signum() <= 0)) {
            throw ErreurMetier.invalide("Capacité invalide");
        }
    }

    // ---------------------------------------------------------------------------------- disponibilités

    /**
     * Ressource.estDisponible(date) : disponible, hors période d'indisponibilité, et (RG16.1 [H]) non affectée à
     * une autre tournée ce jour-là.
     */
    public boolean estDisponible(Ressource r, LocalDate date, String saufTournee, List<Tournee> tournees) {
        if (!r.isDisponible() || indisponibleLe(r, date)) {
            return false;
        }
        return tournees.stream().noneMatch(t -> !t.getId().equals(saufTournee) && t.getDate().equals(date)
                && t.getStatut() != StatutTournee.TERMINEE && t.getRessource().contains(r.getCode()));
    }

    static boolean indisponibleLe(Ressource r, LocalDate d) {
        return r.getIndisponibilite().stream().anyMatch(p -> !d.isBefore(p.getDebut()) && !d.isAfter(p.getFin()));
    }

    /** ressourcesDisponibles(date) : Ressource.listerDisponibles(date) (UC11, UC16). */
    public List<Ressource> ressourcesDisponibles(LocalDate date, String saufTournee) {
        List<Tournee> tournees = depots.tournees().tous();
        return ressources(null).stream().filter(r -> estDisponible(r, date, saufTournee, tournees)).toList();
    }

    /** RG16.3 [H] : au moins un tracteur, une benne et un ouvrier ; RG16.2 [H] bennes >= quantité. */
    public static List<String> manques(List<Ressource> ressources, BigDecimal quantite) {
        List<String> m = new ArrayList<>();
        if (ressources.stream().noneMatch(r -> r instanceof OuvrierSaisonnier)) {
            m.add("aucun ouvrier");
        }
        if (ressources.stream().noneMatch(r -> r instanceof Tracteur)) {
            m.add("aucun tracteur");
        }
        if (ressources.stream().noneMatch(r -> r instanceof Benne)) {
            m.add("aucune benne");
        }
        BigDecimal cap = capaciteBennes(ressources);
        if (cap.compareTo(quantite) < 0) {
            m.add("capacité des bennes " + cap.stripTrailingZeros().toPlainString() + " kg pour "
                    + quantite.stripTrailingZeros().toPlainString() + " kg");
        }
        return m;
    }

    /** Benne.getCapacite() cumulée. */
    public static BigDecimal capaciteBennes(List<Ressource> ressources) {
        return ressources.stream().filter(r -> r instanceof Benne).map(r -> ((Benne) r).getCapacite())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // ---------------------------------------------------------------------------------------------- UC16

    /** UC16 étape 1 : tournées planifiées (les plus proches d'abord). */
    public List<Tournee> tourneesPlanifiees() {
        return depots.tournees().filtrer(t -> t.getStatut() == StatutTournee.PLANIFIEE, Tournee::getDate);
    }

    /** besoinsTournee(idTournee, out ressources) : Tournee.getBesoins() et Ressource.listerDisponibles(date). */
    public BesoinsTournee besoinsTournee(String idTournee) {
        Tournee t = depots.tournees().exiger(idTournee, "Tournée introuvable");
        BesoinsTournee b = new BesoinsTournee();
        b.setIdTournee(t.getId());
        b.setDate(t.getDate());
        b.setQuantiteEstimee(t.getQuantiteEstimee());
        t.getAffectation().stream().filter(a -> !Boolean.TRUE.equals(a.isAnnulee()))
                .forEach(a -> b.getVerger().add(a.getNomVerger() + " (" + a.getQuantiteEstimee()
                        .stripTrailingZeros().toPlainString() + " kg)"));
        if (b.getVerger().isEmpty()) {
            b.getVerger().add("Aucun verger");
        }
        b.setAffectees(new BesoinsTournee.Affectees());
        b.setDisponibles(new BesoinsTournee.Disponibles());
        List<Ressource> affectees = affectees(t);
        b.getAffectees().getUneRessource().addAll(affectees);
        ressourcesDisponibles(t.getDate(), t.getId()).stream().filter(r -> !t.getRessource().contains(r.getCode()))
                .forEach(b.getDisponibles().getUneRessource()::add);
        b.setCapaciteCumulee(capaciteBennes(affectees));
        b.setAffectationsValidees(t.isAffectationsValidees());
        return b;
    }

    /**
     * affecter(idTournee, idRessource) : Ressource.estDisponible(date) puis Tournee.ajouterRessource ;
     * renvoie la capacité cumulée des bennes. E1 « Conflit : ressource déjà affectée » (RG16.1).
     */
    public AffectationConfirmee affecter(String idTournee, String code) {
        Tournee t = tourneePlanifiee(idTournee);
        Ressource r = ressource(code);
        if (t.getRessource().contains(code)) {
            throw ErreurMetier.conflit("Ressource déjà affectée à cette tournée");
        }
        if (!estDisponible(r, t.getDate(), t.getId(), depots.tournees().tous())) {
            throw ErreurMetier.conflit(CONFLIT);
        }
        t.getRessource().add(code);
        t.setAffectationsValidees(false);
        depots.tournees().enregistrer(t);
        return confirmation("Ressource affectée", t);
    }

    /** [D] Retirer une ressource avant validation (correction d'une erreur de saisie). */
    public AffectationConfirmee retirer(String idTournee, String code) {
        Tournee t = tourneePlanifiee(idTournee);
        t.getRessource().remove(code);
        t.setAffectationsValidees(false);
        depots.tournees().enregistrer(t);
        return confirmation("Ressource retirée", t);
    }

    /**
     * validerAffectations(idTournee) : Tournee.verifierCouverture() (RG16.2, RG16.3) ; enregistre, met à jour
     * le calendrier et notifie le chef d'équipe. A1 « Capacité des bennes insuffisante ».
     */
    public String validerAffectations(String idTournee) {
        Tournee t = tourneePlanifiee(idTournee);
        List<Ressource> affectees = affectees(t);
        List<String> manques = manques(affectees, t.getQuantiteEstimee());
        if (capaciteBennes(affectees).compareTo(t.getQuantiteEstimee()) < 0) {
            throw new ErreurMetier(ErreurMetier.Nature.CONFLIT, CAPACITE_INSUFFISANTE, manques);
        }
        if (!manques.isEmpty()) {
            throw new ErreurMetier(ErreurMetier.Nature.CONFLIT, "Ressources insuffisantes", manques);
        }
        t.setAffectationsValidees(true);
        t.getEvenement().add(Horloge.evenement("Ressources affectées : " + String.join(", ", t.getRessource())));
        depots.tournees().enregistrer(t);
        passerelle.diffuser(t.getIdChef(), "Ressources de votre tournée",
                "Tournée du " + Horloge.jour(t.getDate()) + " : " + affectees.stream().map(GestionnaireRessources::libelle)
                        .reduce((a, b) -> a + ", " + b).orElse(""), "/collecte/terrain");
        return "Affectations enregistrées, chef d'équipe notifié";
    }

    public List<Ressource> affectees(Tournee t) {
        return t.getRessource().stream().map(c -> depots.ressources().lire(c)).flatMap(Optional::stream).toList();
    }

    private Tournee tourneePlanifiee(String idTournee) {
        Tournee t = depots.tournees().exiger(idTournee, "Tournée introuvable");
        if (t.getStatut() != StatutTournee.PLANIFIEE) {
            throw ErreurMetier.conflit("Tournée démarrée : affectations impossibles");
        }
        return t;
    }

    private AffectationConfirmee confirmation(String message, Tournee t) {
        AffectationConfirmee c = new AffectationConfirmee();
        c.setMessage(message);
        c.setCapaciteCumulee(capaciteBennes(affectees(t)));
        c.setQuantiteEstimee(t.getQuantiteEstimee());
        return c;
    }

    // ---------------------------------------------------------------------------------------------- UC17

    /** UC17 : calendrier de la semaine (lundi -> dimanche) par ressource ; RG17.1 indisponibilités visibles. */
    public Calendrier calendrier(LocalDate jour, TypeRessource type) {
        LocalDate debut = (jour == null ? Horloge.aujourdhui() : jour).with(DayOfWeek.MONDAY);
        LocalDate fin = debut.plusDays(6);
        List<Tournee> tournees = depots.tournees().filtrer(t -> !t.getDate().isBefore(debut) && !t.getDate().isAfter(fin));
        Calendrier c = new Calendrier();
        c.setDebut(debut);
        c.setFin(fin);
        for (Ressource r : ressources(type)) {
            Calendrier.Ligne l = new Calendrier.Ligne();
            l.setCode(r.getCode());
            l.setType(type(r));
            l.setLibelle(libelle(r));
            for (LocalDate d = debut; !d.isAfter(fin); d = d.plusDays(1)) {
                LocalDate jourCourant = d;
                Calendrier.Ligne.Jour j = new Calendrier.Ligne.Jour();
                j.setDate(d);
                tournees.stream().filter(t -> t.getDate().equals(jourCourant) && t.getRessource().contains(r.getCode()))
                        .findFirst().ifPresent(t -> j.setIdTournee(t.getId()));
                j.setIndisponible(!r.isDisponible() || indisponibleLe(r, d));
                l.getJour().add(j);
            }
            c.getLigne().add(l);
        }
        return c;
    }

    // ---------------------------------------------------------------------------------------------- UC18

    /**
     * UC18 étape 2 : stock de matériel et besoins des tournées planifiées.
     * [H] Chaque tournée planifiée à venir mobilise un lot de filets et un vibreur.
     */
    public Approvisionnements approvisionnements() {
        Approvisionnements a = new Approvisionnements();
        List<Ressource> materiels = ressources(TypeRessource.MATERIEL);
        materiels.forEach(m -> a.getMateriel().add((Materiel) m));
        long tournees = depots.tournees().filtrer(t -> t.getStatut() == StatutTournee.PLANIFIEE
                && !t.getDate().isBefore(Horloge.aujourdhui())).size();
        for (TypeMateriel type : TypeMateriel.values()) {
            Approvisionnements.Besoin b = new Approvisionnements.Besoin();
            b.setType(type);
            b.setQuantite(BigInteger.valueOf(tournees));
            a.getBesoin().add(b);
        }
        a.getApprovisionnement().addAll(depots.approvisionnements().tous().stream()
                .sorted(Comparator.comparing(Approvisionnement::getStatut)
                        .thenComparing(Approvisionnement::getDatePrevue)).toList());
        return a;
    }

    /** UC18 étapes 3-4 : approvisionnement « Prévu » ; RG18.1 quantité > 0 (E1 « Quantité invalide »). */
    public Approvisionnement creerApprovisionnement(Approvisionnement a) {
        if (a.getQuantite() == null || a.getQuantite().signum() <= 0) {
            throw ErreurMetier.invalide(QUANTITE_INVALIDE);
        }
        if (!(depots.ressources().lire(a.getCodeMateriel()).orElse(null) instanceof Materiel)) {
            throw ErreurMetier.invalide("Matériel inconnu : " + a.getCodeMateriel());
        }
        a.setId(Identifiants.nouveau("ap"));
        a.setStatut(StatutApprovisionnement.PREVU);
        return depots.approvisionnements().enregistrer(a);
    }

    /** UC18 A1 : réception confirmée, stock mis à jour, approvisionnement « Livré ». */
    public Approvisionnement confirmerReception(String id) {
        Approvisionnement a = depots.approvisionnements().exiger(id, "Approvisionnement introuvable");
        if (a.getStatut() == StatutApprovisionnement.LIVRE) {
            throw ErreurMetier.conflit("Approvisionnement déjà reçu");
        }
        Materiel m = (Materiel) ressource(a.getCodeMateriel());
        m.setQuantiteStock(m.getQuantiteStock().add(a.getQuantite()));
        depots.ressources().enregistrer(m);
        a.setStatut(StatutApprovisionnement.LIVRE);
        return depots.approvisionnements().enregistrer(a);
    }

    // ---------------------------------------------------------------------------------------------- outils

    public static TypeRessource type(Ressource r) {
        return switch (r) {
            case OuvrierSaisonnier o -> TypeRessource.OUVRIER;
            case Tracteur t -> TypeRessource.TRACTEUR;
            case Benne b -> TypeRessource.BENNE;
            default -> TypeRessource.MATERIEL;
        };
    }

    public static String libelle(Ressource r) {
        return switch (r) {
            case OuvrierSaisonnier o -> "Ouvrier " + o.getNom();
            case Tracteur t -> "Tracteur " + t.getImmatriculation();
            case Benne b -> "Benne " + b.getCode() + " (" + b.getCapacite().stripTrailingZeros().toPlainString() + " kg)";
            case Materiel m -> (m.getType() == TypeMateriel.FILET ? "Filets " : "Vibreurs ") + m.getCode();
            default -> r.getCode();
        };
    }

    /** Quantité affectée à une benne dans une tournée (RG14.1). */
    public static BigDecimal chargeBenne(Tournee t, String idBenne, String saufRecolte) {
        return t.getAffectation().stream()
                .filter(a -> idBenne.equals(a.getIdBenne()) && !a.getIdRecolte().equals(saufRecolte)
                        && a.getQuantiteRecoltee() != null)
                .map(Affectation::getQuantiteRecoltee).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
