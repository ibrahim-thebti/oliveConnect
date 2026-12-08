package tn.oliveconnect.collectes;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import tn.oliveconnect.alertes.AlerteVerger;
import tn.oliveconnect.alertes.StatutAlerte;
import tn.oliveconnect.commun.Accueil;
import tn.oliveconnect.commun.Parametres;
import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.donnees.Depots;
import tn.oliveconnect.metier.Horloge;
import tn.oliveconnect.parametres.GestionnaireParametres;
import tn.oliveconnect.vergers.Verger;

/**
 * UC01 « Consulter la carte des vergers » (E02) et UC02 « Consulter les informations publiques » (E01).
 * [D] Service de lecture transverse rattaché au composant « Collectes » (la carte croise vergers, récoltes et
 * alertes) ; aucune donnée personnelle n'est exposée au visiteur (nom du verger, position, variétés, maturité).
 */
@ApplicationScoped
public class ServiceCarte {

    @Inject
    Depots depots;
    @Inject
    GestionnaireParametres parametres;
    @Inject
    GestionnaireRecoltes recoltes;

    /** Filtres de UC01 étape 3 (tous facultatifs). */
    public record Filtres(Integer maturiteMin, String variete, StatutRecolte statut) {
    }

    /**
     * UC01 : vergers géolocalisés avec maturité et statut de récolte ; A1 vergers de l'agriculteur connecté
     * marqués « mien », vue étendue (demandes et alertes en cours) pour le Responsable de collecte.
     */
    public CarteVergers carte(Filtres f, String idConnecte, Profil profil) {
        List<Recolte> toutes = depots.recoltes().tous();
        Map<String, Recolte> derniere = toutes.stream()
                .collect(Collectors.toMap(Recolte::getIdVerger, Function.identity(),
                        (a, b) -> a.getDateDeclaration().isAfter(b.getDateDeclaration()) ? a : b));
        boolean etendue = profil == Profil.RESPONSABLE_COLLECTE || profil == Profil.ADMINISTRATEUR;
        List<AlerteVerger> alertes = etendue ? depots.alertes().tous() : List.of();
        CarteVergers c = new CarteVergers();
        for (Verger v : depots.vergers().filtrer(x -> true, Verger::getNom)) {
            Recolte r = derniere.get(v.getId());
            StatutRecolte statut = r == null ? null : r.getStatut();
            if (f.maturiteMin() != null && (v.getNiveauMaturite() == null || v.getNiveauMaturite() < f.maturiteMin())) {
                continue;
            }
            if (f.variete() != null && !v.getVariete().contains(f.variete())) {
                continue;
            }
            if (f.statut() != null && f.statut() != statut) {
                continue;
            }
            CarteVergers.VergerCarte x = new CarteVergers.VergerCarte();
            x.setId(v.getId());
            x.setNom(v.getNom());
            x.setLatitude(v.getLatitude());
            x.setLongitude(v.getLongitude());
            x.getVariete().addAll(v.getVariete());
            x.setNiveauMaturite(v.getNiveauMaturite());
            x.setStatutRecolte(statut);
            x.setMien(idConnecte != null && idConnecte.equals(v.getIdAgriculteur()));
            if (etendue) {
                x.setDemandesEnCours((int) toutes.stream()
                        .filter(d -> d.getIdVerger().equals(v.getId()) && GestionnaireRecoltes.active(d)).count());
                x.setAlertesEnCours((int) alertes.stream().filter(a -> a.getIdVerger().equals(v.getId())
                        && (a.getStatut() == StatutAlerte.NOUVELLE || a.getStatut() == StatutAlerte.PRISE_EN_CHARGE))
                        .count());
            }
            c.getVergerCarte().add(x);
        }
        return c;
    }

    /** UC02 : informations publiques de la campagne, listes de référence et aide (rubriques). */
    public Accueil accueil() {
        Parametres p = parametres.parametres();
        Accueil a = new Accueil();
        Optional<CampagneRecolte> c = depots.campagnes().tous().stream()
                .filter(x -> !x.getDateDebut().isAfter(Horloge.aujourdhui()))
                .max(Comparator.comparing(CampagneRecolte::getDateDebut));
        c.ifPresent(x -> {
            a.setCampagne(x.getAnnee());
            a.setDebutCampagne(x.getDateDebut());
        });
        a.setNombreVergers(depots.vergers().tous().size());
        a.setNombreAdherents((int) depots.utilisateurs().tous().stream()
                .filter(u -> u.getProfil() == Profil.AGRICULTEUR && u.isActif()).count());
        BigDecimal q = depots.tournees().tous().stream()
                .filter(t -> c.isEmpty() || !t.getDate().isBefore(c.get().getDateDebut()))
                .flatMap(t -> t.getAffectation().stream())
                .map(af -> Horloge.zeroSiNul(af.getQuantiteRecoltee())).reduce(BigDecimal.ZERO, BigDecimal::add);
        a.setQuantiteCollectee(q);
        a.getVariete().addAll(p.getVariete());
        a.getTypeAlerte().addAll(p.getTypeAlerte());
        a.getClasseQualite().addAll(p.getClasseQualite());
        a.setSeuilMaturite(p.getSeuilMaturite());
        a.getRubrique().addAll(p.getRubrique());
        return a;
    }
}
