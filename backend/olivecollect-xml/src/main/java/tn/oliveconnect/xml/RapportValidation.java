package tn.oliveconnect.xml;

import java.util.List;

/**
 * Résultat de ValidateurXSD.valider : document valide ou non, et rapport d'erreurs (« out rapport » en 2.3).
 */
public record RapportValidation(boolean valide, List<String> erreurs) {

    public RapportValidation {
        erreurs = List.copyOf(erreurs);
    }

    /** Rapport sur une ligne, tel qu'il est journalisé (DocumentXML.rapportErreurs). */
    public String texte() {
        return String.join(" | ", erreurs);
    }
}
