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

import tn.oliveconnect.alertes.AlerteVerger;
import tn.oliveconnect.alertes.Alertes;
import tn.oliveconnect.alertes.GestionnaireAlertes;
import tn.oliveconnect.alertes.ObjectFactory;
import tn.oliveconnect.alertes.SignalementAlerte;
import tn.oliveconnect.api.securite.ProfilsAutorises;
import tn.oliveconnect.api.securite.SessionUtilisateur;
import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.metier.ErreurMetier;

/**
 * Alertes verger :
 * <ul>
 *   <li>POST /api/alertes &lt;signalementAlerte&gt;    -> &lt;confirmation&gt; « Alerte enregistrée (statut Nouvelle) » (UC07, E09)</li>
 *   <li>GET  /api/alertes                         -> &lt;alertes&gt; : les siennes (agriculteur, UC08) ; toutes ou
 *       ?aTraiter=true (Responsable de collecte, UC12)</li>
 *   <li>GET  /api/alertes/{id}                    -> &lt;alerte&gt;</li>
 *   <li>POST /api/alertes/{id}/prise-en-charge    -> « Alerte prise en charge »</li>
 *   <li>POST /api/alertes/{id}/traitement &lt;motif&gt; -> « Alerte traitée, agriculteur notifié » (texte = décision)</li>
 *   <li>POST /api/alertes/{id}/rejet &lt;motif&gt;      -> « Alerte rejetée, agriculteur notifié »</li>
 * </ul>
 */
@Path("alertes")
@RequestScoped
@Produces(MediaType.APPLICATION_XML)
@ProfilsAutorises({Profil.AGRICULTEUR, Profil.RESPONSABLE_COLLECTE})
public class AlertesResource {

    private static final ObjectFactory FABRIQUE = new ObjectFactory();

    @Inject
    GestionnaireAlertes alertes;
    @Context
    HttpServletRequest requete;

    @POST
    @Consumes(MediaType.APPLICATION_XML)
    @ProfilsAutorises(Profil.AGRICULTEUR)
    public Response signaler(String document) {
        SessionUtilisateur s = Xml.session(requete);
        SignalementAlerte saisie = Xml.lire(document, "signalementAlerte", SignalementAlerte.class);
        AlerteVerger a = alertes.signalerAlerte(saisie, s.id());
        return Xml.confirmation("Alerte enregistrée (statut Nouvelle)", a.getId());
    }

    @GET
    public Response lister(@QueryParam("aTraiter") boolean aTraiter) {
        SessionUtilisateur s = Xml.session(requete);
        Alertes x = new Alertes();
        x.getAlerte().addAll(s.profil() == Profil.AGRICULTEUR ? alertes.mesAlertes(s.id()) : alertes.alertes(aTraiter));
        return Xml.ok(x);
    }

    @GET
    @Path("{id}")
    public Response lire(@PathParam("id") String id) {
        SessionUtilisateur s = Xml.session(requete);
        AlerteVerger a = alertes.alerte(id);
        if (s.profil() == Profil.AGRICULTEUR && !a.getIdAgriculteur().equals(s.id())) {
            throw ErreurMetier.interdit(); // RG08.1 : ses propres données
        }
        return Xml.ok(FABRIQUE.createAlerte(a));
    }

    @POST
    @Path("{id}/prise-en-charge")
    @ProfilsAutorises(Profil.RESPONSABLE_COLLECTE)
    public Response prendreEnCharge(@PathParam("id") String id) {
        alertes.prendreEnCharge(id, DemandesResource.nom(Xml.session(requete)));
        return Xml.confirmation("Alerte prise en charge", id);
    }

    @POST
    @Path("{id}/traitement")
    @Consumes(MediaType.APPLICATION_XML)
    @ProfilsAutorises(Profil.RESPONSABLE_COLLECTE)
    public Response traiter(@PathParam("id") String id, String document) {
        alertes.traiter(id, Xml.texte(document, "motif"), DemandesResource.nom(Xml.session(requete)));
        return Xml.confirmation("Alerte traitée, agriculteur notifié", id);
    }

    @POST
    @Path("{id}/rejet")
    @Consumes(MediaType.APPLICATION_XML)
    @ProfilsAutorises(Profil.RESPONSABLE_COLLECTE)
    public Response rejeter(@PathParam("id") String id, String document) {
        alertes.rejeter(id, Xml.texte(document, "motif"), DemandesResource.nom(Xml.session(requete)));
        return Xml.confirmation("Alerte rejetée, agriculteur notifié", id);
    }
}
