package tn.oliveconnect.api;

import java.util.List;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;

import tn.oliveconnect.commun.Erreur;

/** Réponses d'erreur XML (élément &lt;erreur&gt; de commun.xsd). */
public final class Reponses {

    private Reponses() {
    }

    public static Response erreur(Status statut, String message) {
        return erreur(statut, message, List.of());
    }

    public static Response erreur(Status statut, String message, List<String> details) {
        Erreur e = new Erreur();
        e.setMessage(message);
        e.getDetail().addAll(details);
        return Response.status(statut).type(MediaType.APPLICATION_XML_TYPE).entity(e).build();
    }
}
