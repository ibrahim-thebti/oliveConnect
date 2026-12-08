package tn.oliveconnect.metier;

import java.util.List;

/**
 * Règle métier non respectée : le message est celui des maquettes (étape 1.4) et il est affiché tel quel.
 * Les détails complètent le message (alternatives proposées, ressources manquantes…).
 * Les Services REST traduisent la nature de l'erreur en code HTTP ; les composants métier ne connaissent pas HTTP.
 */
public class ErreurMetier extends RuntimeException {

    public enum Nature { NON_AUTHENTIFIE, INTERDIT, INTROUVABLE, INVALIDE, CONFLIT }

    private final Nature nature;
    private final List<String> details;

    public ErreurMetier(Nature nature, String message) {
        this(nature, message, List.of());
    }

    public ErreurMetier(Nature nature, String message, List<String> details) {
        super(message);
        this.nature = nature;
        this.details = List.copyOf(details);
    }

    public Nature nature() {
        return nature;
    }

    public List<String> details() {
        return details;
    }

    public static ErreurMetier invalide(String message) {
        return new ErreurMetier(Nature.INVALIDE, message);
    }

    public static ErreurMetier conflit(String message) {
        return new ErreurMetier(Nature.CONFLIT, message);
    }

    public static ErreurMetier interdit() {
        return new ErreurMetier(Nature.INTERDIT, "Accès non autorisé pour ce profil");
    }
}
