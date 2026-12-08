package tn.oliveconnect.api;

import java.time.LocalDate;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import tn.oliveconnect.api.securite.ProfilsAutorises;
import tn.oliveconnect.collectes.Reception;
import tn.oliveconnect.collectes.Receptions;
import tn.oliveconnect.collectes.SaisieReception;
import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.metier.Horloge;
import tn.oliveconnect.pressoirs.CapacitePressoir;
import tn.oliveconnect.pressoirs.GestionnairePressoirs;
import tn.oliveconnect.pressoirs.ObjectFactory;
import tn.oliveconnect.pressoirs.Pressoir;
import tn.oliveconnect.pressoirs.Pressoirs;

/**
 * Composant « Pressoirs » :
 * <ul>
 *   <li>GET  /api/pressoirs?date=               -> &lt;pressoirs&gt; avec la capacité disponible (UC11, E22)</li>
 *   <li>GET  /api/pressoirs/{id}                -> &lt;pressoir&gt;</li>
 *   <li>POST|PUT /api/pressoirs[/{id}] &lt;pressoir&gt; -> référentiel saisi sur l'intranet (Administrateur) [D]</li>
 *   <li>POST /api/pressoirs/capacites &lt;capacitePressoir&gt; -> « Capacité mise à jour » (UC20, E22)</li>
 *   <li>GET  /api/pressoirs/bennes-attendues?pressoir= -> &lt;bennesAttendues&gt; (UC19, E21)</li>
 *   <li>POST /api/pressoirs/receptions &lt;saisieReception&gt; -> « Réception enregistrée, bordereau XML envoyé »</li>
 *   <li>GET  /api/pressoirs/receptions?pressoir= -> &lt;receptions&gt;</li>
 * </ul>
 * [H] Le Responsable du pressoir choisit son pressoir dans l'écran (le compte n'est pas rattaché à un pressoir).
 */
@Path("pressoirs")
@RequestScoped
@Produces(MediaType.APPLICATION_XML)
@ProfilsAutorises(Profil.RESPONSABLE_PRESSOIR)
public class PressoirsResource {

    private static final ObjectFactory FABRIQUE = new ObjectFactory();

    @Inject
    GestionnairePressoirs pressoirs;

    @GET
    @ProfilsAutorises({Profil.RESPONSABLE_PRESSOIR, Profil.RESPONSABLE_COLLECTE, Profil.RESPONSABLE_LOGISTIQUE,
            Profil.ADMINISTRATEUR})
    public Response lister(@QueryParam("date") String date) {
        LocalDate d = TourneesResource.date(date);
        Pressoirs p = new Pressoirs();
        p.getPressoir().addAll(pressoirs.pressoirs(d == null ? Horloge.aujourdhui() : d));
        return Xml.ok(p);
    }

    @GET
    @Path("{id}")
    @ProfilsAutorises({Profil.RESPONSABLE_PRESSOIR, Profil.RESPONSABLE_COLLECTE, Profil.ADMINISTRATEUR})
    public Response lire(@PathParam("id") String id) {
        return Xml.ok(FABRIQUE.createPressoir(pressoirs.pressoir(id)));
    }

    @POST
    @Consumes(MediaType.APPLICATION_XML)
    @ProfilsAutorises(Profil.ADMINISTRATEUR)
    public Response creer(String document) {
        Pressoir p = Xml.lire(document, "pressoir", Pressoir.class);
        p.setId(null);
        return Xml.confirmation("Pressoir enregistré", pressoirs.enregistrer(p).getId());
    }

    @PUT
    @Path("{id}")
    @Consumes(MediaType.APPLICATION_XML)
    @ProfilsAutorises(Profil.ADMINISTRATEUR)
    public Response modifier(@PathParam("id") String id, String document) {
        Pressoir p = Xml.lire(document, "pressoir", Pressoir.class);
        pressoirs.pressoir(id);
        p.setId(id);
        return Xml.confirmation("Pressoir enregistré", pressoirs.enregistrer(p).getId());
    }

    // ----------------------------------------------------------------------------------------- UC20

    @POST
    @Path("capacites")
    @Consumes(MediaType.APPLICATION_XML)
    public Response communiquerCapacite(String document) {
        CapacitePressoir c = Xml.lire(document, "capacitePressoir", CapacitePressoir.class);
        return Xml.confirmation(pressoirs.communiquerCapacite(c), c.getIdPressoir());
    }

    // ----------------------------------------------------------------------------------------- UC19

    @GET
    @Path("bennes-attendues")
    public Response bennesAttendues(@QueryParam("pressoir") String idPressoir) {
        return Xml.ok(pressoirs.bennesAttendues(vide(idPressoir)));
    }

    @POST
    @Path("receptions")
    @Consumes(MediaType.APPLICATION_XML)
    public Response receptionner(String document) {
        Reception r = pressoirs.receptionner(Xml.lire(document, "saisieReception", SaisieReception.class));
        return Xml.confirmation(r.isBordereauTransmis() ? "Réception enregistrée, bordereau XML envoyé"
                : "Réception enregistrée. Envoi au système du pressoir différé", r.getId());
    }

    @GET
    @Path("receptions")
    @ProfilsAutorises({Profil.RESPONSABLE_PRESSOIR, Profil.RESPONSABLE_COLLECTE})
    public Response receptions(@QueryParam("pressoir") String idPressoir) {
        Receptions r = new Receptions();
        r.getReception().addAll(pressoirs.receptions(vide(idPressoir)));
        return Xml.ok(r);
    }

    private static String vide(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
