package tn.oliveconnect.suivi;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import tn.oliveconnect.collectes.Affectation;
import tn.oliveconnect.collectes.CampagneRecolte;
import tn.oliveconnect.collectes.Reception;
import tn.oliveconnect.collectes.Recolte;
import tn.oliveconnect.collectes.Tournee;
import tn.oliveconnect.donnees.Depots;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.metier.Horloge;
import tn.oliveconnect.vergers.Verger;

/**
 * Composant « Suivi » (3.2) : UC13 « Consulter le tableau de bord de la campagne » (E15).
 * Indicateurs calculés à la demande à partir des tournées et réceptions [D] (pas de données agrégées stockées).
 * RG13.1 [H] rendement = quantité réceptionnée / superficie (kg/ha) ; RG13.2 [H] taux de remplissage moyen ;
 * RG13.3 [H] délais moyens déclaration -> collecte et collecte -> réception (jours).
 */
@ApplicationScoped
public class GestionnaireSuivi {

    @Inject
    Depots depots;

    public GestionnaireSuivi() {
    }

    public GestionnaireSuivi(Depots depots) {
        this.depots = depots;
    }

    /**
     * Tableau de bord filtré par période (dates de tournée), verger et/ou tournée ; sans filtre, la campagne
     * en cours (ou toutes les données si aucune campagne n'est ouverte).
     */
    public TableauBord tableauBord(LocalDate debut, LocalDate fin, String idVerger, String idTournee) {
        if (debut != null && fin != null && fin.isBefore(debut)) {
            throw ErreurMetier.invalide("Période invalide");
        }
        TableauBord tb = new TableauBord();
        LocalDate d = debut;
        if (d == null && fin == null && idVerger == null && idTournee == null) {
            CampagneRecolte c = campagne();
            if (c != null) {
                tb.setCampagne(c.getAnnee());
                d = c.getDateDebut();
            }
        }
        final LocalDate du = d;
        tb.setDebut(du);
        tb.setFin(fin);
        List<Tournee> tournees = depots.tournees().filtrer(t -> (du == null || !t.getDate().isBefore(du))
                && (fin == null || !t.getDate().isAfter(fin))
                && (idTournee == null || t.getId().equals(idTournee))
                && (idVerger == null || t.getAffectation().stream().anyMatch(a -> a.getIdVerger().equals(idVerger))),
                Tournee::getDate);
        List<Reception> receptions = depots.receptions().tous();
        Map<String, Recolte> recoltes = new TreeMap<>();
        depots.recoltes().tous().forEach(r -> recoltes.put(r.getId(), r));
        Map<String, Verger> vergers = new TreeMap<>();
        depots.vergers().tous().forEach(v -> vergers.put(v.getId(), v));

        BigDecimal recolteeTotal = BigDecimal.ZERO;
        BigDecimal recueTotal = BigDecimal.ZERO;
        List<BigDecimal> taux = new ArrayList<>();
        List<Long> delaisDecl = new ArrayList<>();
        List<Long> delaisRecep = new ArrayList<>();
        Map<String, BigDecimal[]> parVerger = new TreeMap<>(); // [recoltée, réceptionnée]
        Map<LocalDate, BigDecimal> parJour = new TreeMap<>();

        for (Tournee t : tournees) {
            List<Reception> recs = receptions.stream().filter(r -> r.getIdTournee().equals(t.getId())).toList();
            BigDecimal recolteeT = BigDecimal.ZERO;
            for (Affectation a : t.getAffectation()) {
                if (Boolean.TRUE.equals(a.isAnnulee()) || (idVerger != null && !a.getIdVerger().equals(idVerger))) {
                    continue;
                }
                BigDecimal q = Horloge.zeroSiNul(a.getQuantiteRecoltee());
                recolteeT = recolteeT.add(q);
                BigDecimal recue = recuePour(a, t, recs);
                BigDecimal[] v = parVerger.computeIfAbsent(a.getIdVerger(), k -> new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO});
                v[0] = v[0].add(q);
                v[1] = v[1].add(recue);
                Recolte r = recoltes.get(a.getIdRecolte());
                if (r != null && a.getQuantiteRecoltee() != null) {
                    delaisDecl.add(Math.max(0, ChronoUnit.DAYS.between(r.getDateDeclaration().toLocalDate(), t.getDate())));
                }
            }
            BigDecimal recueT = BigDecimal.ZERO;
            for (Reception r : recs) {
                if (idVerger != null && !benneDuVerger(t, r.getIdBenne(), idVerger)) {
                    continue;
                }
                recueT = recueT.add(r.getPoids());
                taux.add(r.getTauxRemplissage());
                delaisRecep.add(Math.max(0, ChronoUnit.DAYS.between(t.getDate(), r.getDateHeure().toLocalDate())));
                parJour.merge(r.getDateHeure().toLocalDate(), r.getPoids(), BigDecimal::add);
            }
            recolteeTotal = recolteeTotal.add(recolteeT);
            recueTotal = recueTotal.add(recueT);
            TableauBord.ParTournee pt = new TableauBord.ParTournee();
            pt.setIdTournee(t.getId());
            pt.setDate(t.getDate());
            pt.setQuantiteRecoltee(recolteeT);
            pt.setQuantiteReceptionnee(recueT);
            pt.setTauxRemplissage(moyenne(recs.stream().map(Reception::getTauxRemplissage).toList()));
            tb.getParTournee().add(pt);
        }
        BigDecimal superficieTotale = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal[]> e : parVerger.entrySet()) {
            Verger v = vergers.get(e.getKey());
            if (v == null) {
                continue;
            }
            TableauBord.ParVerger pv = new TableauBord.ParVerger();
            pv.setIdVerger(v.getId());
            pv.setNomVerger(v.getNom());
            pv.setSuperficie(v.getSuperficie());
            pv.setQuantiteRecoltee(e.getValue()[0]);
            pv.setQuantiteReceptionnee(e.getValue()[1]);
            pv.setRendement(rapport(e.getValue()[1], v.getSuperficie()));
            superficieTotale = superficieTotale.add(v.getSuperficie());
            tb.getParVerger().add(pv);
        }
        parJour.forEach((jour, q) -> {
            TableauBord.ParJour pj = new TableauBord.ParJour();
            pj.setDate(jour);
            pj.setQuantiteReceptionnee(q);
            tb.getParJour().add(pj);
        });
        tb.setQuantiteRecoltee(recolteeTotal);
        tb.setQuantiteReceptionnee(recueTotal);
        tb.setRendementMoyen(rapport(recueTotal, superficieTotale));
        tb.setDelaiDeclarationCollecte(moyenne(delaisDecl.stream().map(BigDecimal::valueOf).toList()));
        tb.setDelaiCollecteReception(moyenne(delaisRecep.stream().map(BigDecimal::valueOf).toList()));
        tb.setTauxRemplissageMoyen(moyenne(taux));
        return tb;
    }

    /** Campagne en cours, sans en créer (lecture seule). */
    CampagneRecolte campagne() {
        LocalDate j = Horloge.aujourdhui();
        return depots.campagnes().tous().stream()
                .filter(c -> !c.getDateDebut().isAfter(j) && (c.getDateFin() == null || !c.getDateFin().isBefore(j)))
                .max((a, b) -> a.getDateDebut().compareTo(b.getDateDebut())).orElse(null);
    }

    /**
     * [H] Quantité réceptionnée attribuée à un verger : poids des bennes, réparti au prorata des quantités récoltées
     * des vergers chargés dans la même benne.
     */
    private static BigDecimal recuePour(Affectation a, Tournee t, List<Reception> recs) {
        if (a.getIdBenne() == null || a.getQuantiteRecoltee() == null) {
            return BigDecimal.ZERO;
        }
        Reception r = recs.stream().filter(x -> x.getIdBenne().equals(a.getIdBenne())).findFirst().orElse(null);
        if (r == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal charge = t.getAffectation().stream()
                .filter(x -> !Boolean.TRUE.equals(x.isAnnulee()) && a.getIdBenne().equals(x.getIdBenne()))
                .map(x -> Horloge.zeroSiNul(x.getQuantiteRecoltee())).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (charge.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return r.getPoids().multiply(a.getQuantiteRecoltee()).divide(charge, 1, RoundingMode.HALF_UP);
    }

    private static boolean benneDuVerger(Tournee t, String idBenne, String idVerger) {
        return t.getAffectation().stream().anyMatch(a -> idVerger.equals(a.getIdVerger()) && idBenne.equals(a.getIdBenne()));
    }

    private static BigDecimal rapport(BigDecimal a, BigDecimal b) {
        return b == null || b.signum() == 0 ? BigDecimal.ZERO : a.divide(b, 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal moyenne(List<BigDecimal> valeurs) {
        if (valeurs.isEmpty()) {
            return BigDecimal.ZERO;
        }
        return valeurs.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(valeurs.size()), 1, RoundingMode.HALF_UP);
    }
}
