package tn.oliveconnect.xml;

/** Échec de sérialisation ou de désérialisation d'un document XML. */
public class ErreurXML extends RuntimeException {

    public ErreurXML(String message, Throwable cause) {
        super(message, cause);
    }
}
