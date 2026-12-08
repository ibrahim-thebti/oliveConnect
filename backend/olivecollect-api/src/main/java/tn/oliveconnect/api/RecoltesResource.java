package tn.oliveconnect.api;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import tn.oliveconnect.api.securite.ProfilsAutorises;
import tn.oliveconnect.api.securite.SessionUtilisateur;
import tn.oliveconnect.collectes.DeclarationRecolte;
import tn.oliveconnect.collectes.GestionnaireRecoltes;
import tn.oliveconnect.collectes.ModificationCollecte;
import tn.oliveconnect.collectes.Recolte;
import tn.oliveconnect.comptes.Profil;

/**
 * Récoltes de l'agriculteur : UC05/UC27/UC28 « Déclarer une récolte » (E07), UC06 « Gérer sa collecte prévue »
 * (E08), UC08 « Suivre l'avancement de ses récoltes » (E10).
 * <ul>
 *   <li>POST   /api/recoltes &lt;declarationRecolte&gt;  -> &lt;confirmation&gt; « Déclaration envoyée : en attente de validation »</li>
 *   <li>GET    /api/recoltes?prevues=true           -> &lt;collectesPrevues&gt; (toutes ses récoltes, ou les collectes prévues)</li>
 *   <li>PUT    /api/recoltes/{id} &lt;modificationCollecte&gt; -> &lt;confirmation&gt;</li>
 *   <li>DELETE /api/recoltes/{id}                   -> &lt;confirmation&gt; (annulation de la collecte)</li>
 * </ul>
 */
@Path("recoltes")
@RequestScoped
@Produces(MediaType.APPLICATION_XML)
@ProfilsAutorises(Profil.AGRICULTEUR)
public class RecoltesResource {

    @Inject
    GestionnaireRecoltes recoltes;
    @Context
    HttpServletRequest requete;

    @POST
    @Consumes(MediaType.APPLICATION_XML)
    public Response declarer(String document) {
        SessionUtilisateur s = Xml.session(requete);
        DeclarationRecolte d = Xml.lire(document, "declarationRecolte", DeclarationRecolte.class);
        Recolte r = recoltes.declarerRecolte(d, s.id());
        return Xml.confirmation("Déclaration envoyée : en attente de validation", r.getId());
    }

    @GET
    public Response miennes(@QueryParam("prevues") boolean prevues) {
        return Xml.ok(recoltes.mesRecoltes(Xml.session(requete).id(), prevues));
    }

    @PUT
    @Path("{id}")
    @Consumes(MediaType.APPLICATION_XML)
    public Response modifier(@PathParam("id") String id, String document) {
        ModificationCollecte m = Xml.lire(document, "modificationCollecte", ModificationCollecte.class);
        recoltes.modifierCollecte(id, m, Xml.session(requete).id());
        return Xml.confirmation("Modification enregistrée, le responsable de collecte est informé", id);
    }

    @DELETE
    @Path("{id}")
    public Response annuler(@PathParam("id") String id) {
        recoltes.annulerCollecte(id, Xml.session(requete).id());
        return Xml.confirmation("Collecte annulée, le responsable de collecte est informé", id);
    }
}
