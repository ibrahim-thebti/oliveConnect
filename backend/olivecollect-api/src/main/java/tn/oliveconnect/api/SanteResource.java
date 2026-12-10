package tn.oliveconnect.api;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import tn.oliveconnect.commun.Sante;
import tn.oliveconnect.donnees.EntrepotXML;

/** GET /api/sante : contrôle du déploiement (serveur d'application et base BaseX joignable). */
@Path("sante")
@RequestScoped
public class SanteResource {

    @Inject
    EntrepotXML entrepot;

    @GET
    @Produces(MediaType.APPLICATION_XML)
    public Response sante() {
        Sante s = new Sante();
        s.setApplication("OliveConnect");
        s.setVersion("0.1.0");
        s.setBaseDisponible(entrepot.disponible());
        return Xml.ok(s);
    }
}
