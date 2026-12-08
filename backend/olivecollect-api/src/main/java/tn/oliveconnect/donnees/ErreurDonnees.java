package tn.oliveconnect.donnees;

/** Échec d'accès à la base XML (base injoignable, document refusé, requête invalide). */
public class ErreurDonnees extends RuntimeException {

    public ErreurDonnees(String message) {
        super(message);
    }

    public ErreurDonnees(String message, Throwable cause) {
        super(message, cause);
    }
}
