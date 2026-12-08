package tn.oliveconnect.api;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import tn.oliveconnect.alertes.Notifications;
import tn.oliveconnect.alertes.ObjectFactory;
import tn.oliveconnect.alertes.PasserelleNotification;
import tn.oliveconnect.api.securite.ProfilsAutorises;

/**
 * UC09 « Consulter ses notifications » (E11).
 * [D] Ouvert à tous les profils connectés : les employés reçoivent aussi des notifications (tournée planifiée,
 * affectations, incidents, documents invalides) ; l'écran E11 est partagé.
 * <ul>
 *   <li>GET  /api/notifications              -> &lt;notifications&gt; (non lues d'abord)</li>
 *   <li>POST /api/notifications/{id}/lecture -> &lt;notification&gt;</li>
 *   <li>POST /api/notifications/lecture      -> &lt;confirmation&gt; « Toutes les notifications sont lues »</li>
 * </ul>
 */
@Path("notifications")
@RequestScoped
@Produces(MediaType.APPLICATION_XML)
@ProfilsAutorises
public class NotificationsResource {

    private static final ObjectFactory FABRIQUE = new ObjectFactory();

    @Inject
    PasserelleNotification passerelle;
    @Context
    HttpServletRequest requete;

    @GET
    public Response lister() {
        Notifications n = new Notifications();
        n.getNotification().addAll(passerelle.mesNotifications(Xml.session(requete).id()));
        return Xml.ok(n);
    }

    @POST
    @Path("{id}/lecture")
    public Response lire(@PathParam("id") String id) {
        return Xml.ok(FABRIQUE.createNotification(passerelle.marquerLue(Xml.session(requete).id(), id)));
    }

    @POST
    @Path("lecture")
    public Response toutLire() {
        passerelle.toutMarquerLu(Xml.session(requete).id());
        return Xml.confirmation("Toutes les notifications sont lues", null);
    }
}
