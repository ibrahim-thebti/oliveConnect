package tn.oliveconnect.api;

import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import tn.oliveconnect.donnees.ErreurDonnees;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.xml.ErreurXML;

/** Traduction des erreurs des composants en réponses HTTP avec un document &lt;erreur&gt;. */
public final class TraductionErreurs {

    private static final Logger LOG = Logger.getLogger(TraductionErreurs.class.getName());

    private TraductionErreurs() {
    }

    @Provider
    public static class Metier implements ExceptionMapper<ErreurMetier> {
        @Override
        public Response toResponse(ErreurMetier e) {
            Status s = switch (e.nature()) {
                case NON_AUTHENTIFIE -> Status.UNAUTHORIZED;
                case INTERDIT -> Status.FORBIDDEN;
                case INTROUVABLE -> Status.NOT_FOUND;
                case INVALIDE -> Status.BAD_REQUEST;
                case CONFLIT -> Status.CONFLICT;
            };
            return Reponses.erreur(s, e.getMessage(), e.details());
        }
    }

    @Provider
    public static class Xml implements ExceptionMapper<ErreurXML> {
        @Override
        public Response toResponse(ErreurXML e) {
            return Reponses.erreur(Status.BAD_REQUEST, "Document XML invalide", java.util.List.of(e.getMessage()));
        }
    }

    @Provider
    public static class Donnees implements ExceptionMapper<ErreurDonnees> {
        @Override
        public Response toResponse(ErreurDonnees e) {
            LOG.log(Level.SEVERE, "Accès aux données : {0}", e.getMessage());
            // Le détail technique reste dans le journal du serveur
            return Reponses.erreur(Status.SERVICE_UNAVAILABLE, "Service momentanément indisponible");
        }
    }
}
