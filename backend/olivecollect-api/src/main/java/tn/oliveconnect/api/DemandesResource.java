package tn.oliveconnect.api;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import tn.oliveconnect.api.securite.ProfilsAutorises;
import tn.oliveconnect.api.securite.SessionUtilisateur;
import tn.oliveconnect.collectes.GestionnaireRecoltes;
import tn.oliveconnect.collectes.Recoltes;
import tn.oliveconnect.comptes.Profil;

/**
 * UC10 « Valider une demande de récolte » (E12), Responsable de collecte :
 * <ul>
 *   <li>GET  /api/demandes?urgentes=true       -> &lt;recoltes&gt; (en attente, par priorité)</li>
 *   <li>GET  /api/demandes/{id}                -> &lt;detailDemande&gt; (avec météo et maturité)</li>
 *   <li>POST /api/demandes/{id}/validation     -> &lt;confirmation&gt; « Demande validée, l'agriculteur est notifié »</li>
 *   <li>POST /api/demandes/{id}/refus &lt;motif&gt;  -> &lt;confirmation&gt; | 400 « Motif obligatoire »</li>
 * </ul>
 */
@Path("demandes")
@RequestScoped
@Produces(MediaType.APPLICATION_XML)
@ProfilsAutorises(Profil.RESPONSABLE_COLLECTE)
public class DemandesResource {

    @Inject
    GestionnaireRecoltes recoltes;
    @Context
    HttpServletRequest requete;

    @GET
    public Response aValider(@QueryParam("urgentes") boolean urgentes) {
        Recoltes r = new Recoltes();
        r.getRecolte().addAll(recoltes.demandesAValider(urgentes));
        return Xml.ok(r);
    }

    @GET
    @Path("{id}")
    public Response detail(@PathParam("id") String id) {
        return Xml.ok(recoltes.detail(id));
    }

    @POST
    @Path("{id}/validation")
    public Response valider(@PathParam("id") String id) {
        recoltes.valider(id, nom(Xml.session(requete)));
        return Xml.confirmation("Demande validée, l'agriculteur est notifié", id);
    }

    @POST
    @Path("{id}/refus")
    @Consumes(MediaType.APPLICATION_XML)
    public Response refuser(@PathParam("id") String id, String document) {
        recoltes.refuser(id, Xml.texte(document, "motif"), nom(Xml.session(requete)));
        return Xml.confirmation("Demande refusée, l'agriculteur est notifié", id);
    }

    static String nom(SessionUtilisateur s) {
        return s.prenom() == null ? s.nom() : s.prenom() + " " + s.nom();
    }
}
