package tn.oliveconnect.pressoirs;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Logger;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import tn.oliveconnect.alertes.PasserelleNotification;
import tn.oliveconnect.collectes.Affectation;
import tn.oliveconnect.collectes.BennesAttendues;
import tn.oliveconnect.collectes.Reception;
import tn.oliveconnect.collectes.SaisieReception;
import tn.oliveconnect.collectes.StatutTournee;
import tn.oliveconnect.collectes.Tournee;
import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.donnees.Depots;
import tn.oliveconnect.donnees.Identifiants;
import tn.oliveconnect.echanges.GestionnaireEchangesXML;
import tn.oliveconnect.echanges.InterfaceSystemePressoir;
import tn.oliveconnect.echanges.Sens;
import tn.oliveconnect.echanges.SourceIndisponible;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.metier.Horloge;
import tn.oliveconnect.parametres.GestionnaireParametres;
import tn.oliveconnect.ressources.Benne;
import tn.oliveconnect.ressources.Ressource;

/**
 * Composant « Pressoirs » (3.2), interface IPressoirs : Pressoir.getCapacitesDisponibles(), verifierCapacite
 * (UC11) ; UC19 « Réceptionner une benne » (E21) ; UC20 « Communiquer la capacité de traitement » (E22).
 * [D] Contrôle GestionnairePressoirs : UC19 et UC20 ne sont pas prioritaires, il n'apparaît pas dans la 2.3.
 */
@ApplicationScoped
public class GestionnairePressoirs {

    private static final Logger LOG = Logger.getLogger(GestionnairePressoirs.class.getName());

    static final String POIDS_INVALIDE = "Poids invalide";
    static final String CAPACITE_INVALIDE = "Capacité invalide";
    static final String ENVOI_DIFFERE = "Envoi au système du pressoir différé";

    @Inject
    Depots depots;
    @Inject
    GestionnaireParametres parametres;
    @Inject
    GestionnaireEchangesXML echanges;
    @Inject
    InterfaceSystemePressoir systemePressoir;
    @Inject
    PasserelleNotification passerelle;

    public GestionnairePressoirs() {
    }

    /** Pour les tests : échanges et système du pressoir peuvent être absents (null) si non utilisés. */
    public GestionnairePressoirs(Depots depots, GestionnaireParametres parametres, GestionnaireEchangesXML echanges,
            InterfaceSystemePressoir systemePressoir, PasserelleNotification passerelle) {
        this.depots = depots;
        this.parametres = parametres;
        this.echanges = echanges;
        this.systemePressoir = systemePressoir;
        this.passerelle = passerelle;
    }

    // ------------------------------------------------------------------------------------- capacités

    /** Pressoirs avec leur /capaciteDisponible à une date (getCapacitesDisponibles, UC11). */
    public List<Pressoir> pressoirs(LocalDate date) {
        List<Tournee> tournees = depots.tournees().tous();
        return depots.pressoirs().tous().stream().sorted(Comparator.comparing(Pressoir::getNom))
                .peek(p -> p.setCapaciteDisponible(capaciteDisponible(p, date, null, tournees)))
                .toList();
    }

    public Pressoir pressoir(String id) {
        return depots.pressoirs().exiger(id, "Pressoir introuvable");
    }

    /** RG20.2 : dernière capacité connue à cette date (null si aucune). */
    public static BigDecimal capaciteConnue(Pressoir p, LocalDate date) {
        return p.getCapaciteTraitement().stream().filter(c -> !c.getDate().isAfter(date))
                .max(Comparator.comparing(CapaciteTraitement::getDate)).map(CapaciteTraitement::getCapacite)
                .orElse(null);
    }

    /** /capaciteDisponible : capacité connue moins les quantités des tournées livrées ce jour-là (RG11.4). */
    public BigDecimal capaciteDisponible(Pressoir p, LocalDate date, String saufTournee, List<Tournee> tournees) {
        BigDecimal cap = capaciteConnue(p, date);
        if (cap == null) {
            return null;
        }
        BigDecimal prevu = tournees.stream()
                .filter(t -> t.getIdPressoir().equals(p.getId()) && t.getDate().equals(date)
                        && !t.getId().equals(saufTournee))
                .map(Tournee::getQuantiteEstimee).reduce(BigDecimal.ZERO, BigDecimal::add);
        return cap.subtract(prevu);
    }

    /** Pressoir.verifierCapacite(quantiteEstimee) à la date de la tournée. */
    public boolean verifierCapacite(Pressoir p, LocalDate date, BigDecimal quantite) {
        BigDecimal dispo = capaciteDisponible(p, date, null, depots.tournees().tous());
        return dispo != null && dispo.compareTo(quantite) >= 0;
    }

    /** [D] Saisie d'un pressoir (référentiel, application intranet). */
    public Pressoir enregistrer(Pressoir p) {
        if (p.getId() == null) {
            p.setId(Identifiants.nouveau("p"));
        } else {
            depots.pressoirs().lire(p.getId()).ifPresent(a -> {
                p.getCapaciteTraitement().clear();
                p.getCapaciteTraitement().addAll(a.getCapaciteTraitement());
            });
        }
        p.setCapaciteDisponible(null);
        return depots.pressoirs().enregistrer(p);
    }

    /**
     * UC20 : enregistre la capacité (RG20.1 >= 0, E1 « Capacité invalide »), produit le document XML de capacité,
     * le valide (UC26) et l'envoie au système du pressoir.
     */
    public String communiquerCapacite(CapacitePressoir c) {
        if (c.getCapacite() == null || c.getCapacite().signum() < 0) {
            throw ErreurMetier.invalide(CAPACITE_INVALIDE);
        }
        pressoir(c.getIdPressoir());
        echanges.chargerCapacite(c);
        GestionnaireEchangesXML.Produit doc = echanges.produire(c, "capacitePressoir", Sens.EXPORT);
        if (!doc.valide()) {
            return "Capacité mise à jour (document XML invalide : non transmis)";
        }
        try {
            systemePressoir.transmettreCapacite(doc.xml());
            return "Capacité mise à jour";
        } catch (SourceIndisponible e) {
            LOG.warning(e.getMessage());
            return "Capacité mise à jour (" + ENVOI_DIFFERE + ")";
        }
    }

    // ---------------------------------------------------------------------------------------- UC19

    /** UC19 étape 2 : bennes attendues — bennes des tournées en cours ou terminées non encore réceptionnées. */
    public BennesAttendues bennesAttendues(String idPressoir) {
        BennesAttendues b = new BennesAttendues();
        List<Reception> recues = depots.receptions().tous();
        depots.tournees().filtrer(t -> t.getStatut() != StatutTournee.PLANIFIEE
                        && (idPressoir == null || t.getIdPressoir().equals(idPressoir)), Tournee::getDate)
                .forEach(t -> {
                    Set<String> bennes = new LinkedHashSet<>();
                    t.getAffectation().stream().map(Affectation::getIdBenne).filter(x -> x != null).forEach(bennes::add);
                    if (bennes.isEmpty()) {
                        t.getRessource().stream().filter(c -> depots.ressources().lire(c).orElse(null) instanceof Benne)
                                .forEach(bennes::add);
                    }
                    for (String idBenne : bennes) {
                        boolean dejaRecue = recues.stream().anyMatch(r -> r.getIdTournee().equals(t.getId())
                                && r.getIdBenne().equals(idBenne));
                        Optional<Ressource> res = depots.ressources().lire(idBenne);
                        if (dejaRecue || !(res.orElse(null) instanceof Benne benne)) {
                            continue;
                        }
                        BennesAttendues.BenneAttendue x = new BennesAttendues.BenneAttendue();
                        x.setIdTournee(t.getId());
                        x.setDateTournee(t.getDate());
                        x.setIdPressoir(t.getIdPressoir());
                        x.setNomPressoir(t.getNomPressoir());
                        x.setIdBenne(idBenne);
                        x.setCapacite(benne.getCapacite());
                        BigDecimal q = BigDecimal.ZERO;
                        for (Affectation a : t.getAffectation()) {
                            if (idBenne.equals(a.getIdBenne())) {
                                x.getVerger().add(a.getNomVerger());
                                q = q.add(Horloge.zeroSiNul(a.getQuantiteRecoltee()));
                            }
                        }
                        if (x.getVerger().isEmpty()) {
                            x.getVerger().add("—");
                        }
                        x.setQuantiteRecoltee(q);
                        b.getBenneAttendue().add(x);
                    }
                });
        return b;
    }

    /**
     * UC19 étapes 3-7 : RG19.1 poids > 0, RG19.2 qualité de la liste paramétrée, RG19.3 une seule réception par
     * benne et par tournée ; bordereau XML produit, validé (UC26) et transmis (E1 : envoi différé, E2 : invalide).
     */
    public Reception receptionner(SaisieReception s) {
        if (s.getPoids() == null || s.getPoids().signum() <= 0) {
            throw ErreurMetier.invalide(POIDS_INVALIDE);
        }
        if (!parametres.qualiteConnue(s.getClasseQualite())) {
            throw ErreurMetier.invalide("Qualité invalide");
        }
        Tournee t = depots.tournees().exiger(s.getIdTournee(), "Tournée introuvable");
        if (!(depots.ressources().lire(s.getIdBenne()).orElse(null) instanceof Benne benne)) {
            throw ErreurMetier.invalide("Benne inconnue");
        }
        // [H] Même règle que la liste des bennes attendues (étape 2) : tournée démarrée et benne de cette tournée
        boolean benneDeLaTournee = t.getRessource().contains(benne.getCode())
                || t.getAffectation().stream().anyMatch(a -> benne.getCode().equals(a.getIdBenne()));
        if (t.getStatut() == StatutTournee.PLANIFIEE || !benneDeLaTournee) {
            throw ErreurMetier.conflit("Benne non attendue pour cette tournée");
        }
        if (depots.receptions().existe(r -> r.getIdTournee().equals(t.getId()) && r.getIdBenne().equals(benne.getCode()))) {
            throw ErreurMetier.conflit("Benne déjà réceptionnée pour cette tournée");
        }
        Reception r = new Reception();
        r.setId(Identifiants.nouveau("rc"));
        r.setIdTournee(t.getId());
        r.setIdBenne(benne.getCode());
        r.setIdPressoir(t.getIdPressoir());
        r.setDateHeure(Horloge.maintenant());
        r.setPoids(s.getPoids());
        r.setClasseQualite(s.getClasseQualite());
        r.setTauxRemplissage(s.getPoids().multiply(BigDecimal.valueOf(100))
                .divide(benne.getCapacite(), 1, RoundingMode.HALF_UP));
        r.setBordereauTransmis(false);
        depots.receptions().enregistrer(r);
        transmettreBordereau(r, true);
        return depots.receptions().lire(r.getId()).orElse(r);
    }

    /** Bordereau XML de réception : produit, validé, transmis ; journalisé dans tous les cas. */
    boolean transmettreBordereau(Reception r, boolean signaler) {
        BordereauReception b = new BordereauReception();
        b.setIdReception(r.getId());
        b.setIdPressoir(r.getIdPressoir());
        b.setIdTournee(r.getIdTournee());
        b.setIdBenne(r.getIdBenne());
        b.setDateHeure(r.getDateHeure());
        b.setPoids(r.getPoids());
        b.setClasseQualite(r.getClasseQualite());
        GestionnaireEchangesXML.Produit doc = echanges.produire(b, "bordereauReception", Sens.EXPORT);
        if (!doc.valide()) {
            return false; // E2 : rapport journalisé et signalé ; la réception reste enregistrée
        }
        try {
            systemePressoir.transmettreBordereau(doc.xml());
            r.setBordereauTransmis(true);
            depots.receptions().enregistrer(r);
            return true;
        } catch (SourceIndisponible e) {
            // E1 : bordereau conservé, nouvel essai au prochain cycle, Administrateur informé (une fois)
            if (signaler) {
                passerelle.diffuserAuProfil(Profil.ADMINISTRATEUR, "Système du pressoir injoignable",
                    "Bordereau de la réception " + r.getId() + " non transmis : nouvel essai au prochain cycle",
                    "/administration/echanges");
            }
            return false;
        }
    }

    /** Nouvel essai de transmission des bordereaux en attente (import périodique, UC19 E1). */
    public int retransmettreBordereaux() {
        int n = 0;
        for (Reception r : depots.receptions().filtrer(x -> !x.isBordereauTransmis())) {
            if (transmettreBordereau(r, false)) {
                n++;
            }
        }
        return n;
    }

    public List<Reception> receptions(String idPressoir) {
        return depots.receptions().filtrer(r -> idPressoir == null || r.getIdPressoir().equals(idPressoir)).stream()
                .sorted(Comparator.comparing(Reception::getDateHeure).reversed()).toList();
    }
}
