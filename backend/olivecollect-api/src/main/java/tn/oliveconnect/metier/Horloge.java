package tn.oliveconnect.metier;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

import tn.oliveconnect.commun.Evenement;

/** Date et heure de la coopérative (Tunisie) et petits outils communs aux composants métier. */
public final class Horloge {

    public static final ZoneId FUSEAU = ZoneId.of("Africa/Tunis");

    private Horloge() {
    }

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Date lisible dans les messages et notifications (jj/mm/aaaa, comme les écrans). */
    public static String jour(LocalDate d) {
        return d == null ? "" : JOUR.format(d);
    }

    public static LocalDate aujourdhui() {
        return LocalDate.now(FUSEAU);
    }

    public static LocalDateTime maintenant() {
        return LocalDateTime.now(FUSEAU).truncatedTo(ChronoUnit.SECONDS);
    }

    /** Ligne d'historique horodatée (UC08 : historique des changements de statut). */
    public static Evenement evenement(String libelle) {
        Evenement e = new Evenement();
        e.setDateHeure(maintenant());
        e.setLibelle(libelle);
        return e;
    }

    public static BigDecimal arrondi(BigDecimal v, int decimales) {
        return v.setScale(decimales, RoundingMode.HALF_UP);
    }

    public static BigDecimal zeroSiNul(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    /** Texte non vide après suppression des espaces (champ « obligatoire »). */
    public static boolean renseigne(String s) {
        return s != null && !s.isBlank();
    }
}
