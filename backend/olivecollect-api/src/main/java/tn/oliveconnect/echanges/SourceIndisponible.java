package tn.oliveconnect.echanges;

/** Système externe injoignable ou en erreur (UC23 E2, UC19 E1) : l'échec est journalisé et réessayé. */
public class SourceIndisponible extends Exception {

    public SourceIndisponible(String message) {
        super(message);
    }
}
