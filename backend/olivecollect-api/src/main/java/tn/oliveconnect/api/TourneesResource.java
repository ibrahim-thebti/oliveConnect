package tn.oliveconnect.api;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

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
import tn.oliveconnect.collectes.GestionnaireTournees;
import tn.oliveconnect.collectes.ObjectFactory;
import tn.oliveconnect.collectes.PlanificationTournee;
import tn.oliveconnect.collectes.SaisieAvancement;
import tn.oliveconnect.collectes.StatutTournee;
import tn.oliveconnect.collectes.Tournee;
import tn.oliveconnect.collectes.Tournees;
import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.metier.ErreurMetier;

/**
 * Tournées de collecte : UC11 « Planifier une tournée » (E13, Responsable de collecte) et UC14 « Mettre à jour
 * l'avancement » (E16, Chef d'équipe).
 * <ul>
 *   <li>GET  /api/tournees/preparation?date=        -> &lt;preparationPlanification&gt;</li>
 *   <li>POST /api/tournees/evaluation &lt;planificationTournee&gt; -> &lt;bilanTournee&gt;</li>
 *   <li>POST /api/tournees &lt;planificationTournee&gt;   -> &lt;confirmation&gt; « Tournée planifiée : agriculteurs et logistique notifiés »</li>
 *   <li>GET  /api/tournees?statut=                  -> &lt;tournees&gt; (le Chef d'équipe ne voit que les siennes)</li>
 *   <li>GET  /api/tournees/{id}                     -> &lt;tournee&gt;</li>
 *   <li>POST /api/tournees/{id}/demarrage           -> &lt;confirmation&gt; « Tournée démarrée »</li>
 *   <li>POST /api/tournees/{id}/avancement &lt;saisieAvancement&gt; -> &lt;confirmation&gt; « Avancement : xx % »</li>
 *   <li>POST /api/tournees/{id}/incidents &lt;motif&gt;   -> &lt;confirmation&gt;</li>
 *   <li>POST /api/tournees/{id}/fin                 -> &lt;confirmation&gt; « Tournée terminée »</li>
 * </ul>
 */
@Path("tournees")
@RequestScoped
@Produces(MediaType.APPLICATION_XML)
@ProfilsAutorises({Profil.RESPONSABLE_COLLECTE, Profil.CHEF_EQUIPE, Profil.RESPONSABLE_LOGISTIQUE,
        Profil.RESPONSABLE_PRESSOIR, Profil.ADMINISTRATEUR})
public class TourneesResource {

    private static final ObjectFactory FABRIQUE = new ObjectFactory();

    @Inject
    GestionnaireTournees tournees;
    @Context
    HttpServletRequest requete;

    // ----------------------------------------------------------------------------------------- UC11

    @GET
    @Path("preparation")
    @ProfilsAutorises(Profil.RESPONSABLE_COLLECTE)
    public Response preparation(@QueryParam("date") String date) {
        return Xml.ok(tournees.preparerPlanification(date(date)));
    }

    @POST
    @Path("evaluation")
    @Consumes(MediaType.APPLICATION_XML)
    @ProfilsAutorises(Profil.RESPONSABLE_COLLECTE)
    public Response evaluer(String document) {
        return Xml.ok(tournees.evaluer(Xml.lire(document, "planificationTournee", PlanificationTournee.class)));
    }

    @POST
    @Consumes(MediaType.APPLICATION_XML)
    @ProfilsAutorises(Profil.RESPONSABLE_COLLECTE)
    public Response planifier(String document) {
        Tournee t = tournees.planifierTournee(Xml.lire(document, "planificationTournee", PlanificationTournee.class));
        return Xml.confirmation("Tournée planifiée : agriculteurs et logistique notifiés", t.getId());
    }

    // ------------------------------------------------------------------------------------ consultation

    @GET
    public Response lister(@QueryParam("statut") String statut) {
        SessionUtilisateur s = Xml.session(requete);
        Tournees x = new Tournees();
        if (s.profil() == Profil.CHEF_EQUIPE) {
            x.getTournee().addAll(tournees.mesTournees(s.id()));
        } else {
            x.getTournee().addAll(tournees.tournees(statut(statut)));
        }
        return Xml.ok(x);
    }

    @GET
    @Path("{id}")
    public Response lire(@PathParam("id") String id) {
        SessionUtilisateur s = Xml.session(requete);
        Tournee t = tournees.tournee(id);
        if (s.profil() == Profil.CHEF_EQUIPE && !t.getIdChef().equals(s.id())) {
            throw ErreurMetier.interdit();
        }
        return Xml.ok(FABRIQUE.createTournee(t));
    }

    // ----------------------------------------------------------------------------------------- UC14

    @POST
    @Path("{id}/demarrage")
    @ProfilsAutorises(Profil.CHEF_EQUIPE)
    public Response demarrer(@PathParam("id") String id) {
        tournees.demarrer(id, Xml.session(requete).id());
        return Xml.confirmation("Tournée démarrée", id);
    }

    @POST
    @Path("{id}/avancement")
    @Consumes(MediaType.APPLICATION_XML)
    @ProfilsAutorises(Profil.CHEF_EQUIPE)
    public Response avancement(@PathParam("id") String id, String document) {
        SaisieAvancement saisie = Xml.lire(document, "saisieAvancement", SaisieAvancement.class);
        Tournee t = tournees.saisirAvancement(id, saisie, Xml.session(requete).id());
        return Xml.confirmation("Avancement : " + t.getAvancement() + " %", id);
    }

    @POST
    @Path("{id}/incidents")
    @Consumes(MediaType.APPLICATION_XML)
    @ProfilsAutorises(Profil.CHEF_EQUIPE)
    public Response incident(@PathParam("id") String id, String document) {
        tournees.signalerIncident(id, Xml.texte(document, "motif"), Xml.session(requete).id());
        return Xml.confirmation("Observation enregistrée, le responsable de collecte est informé", id);
    }

    @POST
    @Path("{id}/fin")
    @ProfilsAutorises(Profil.CHEF_EQUIPE)
    public Response terminer(@PathParam("id") String id) {
        tournees.terminer(id, Xml.session(requete).id());
        return Xml.confirmation("Tournée terminée", id);
    }

    static LocalDate date(String texte) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(texte);
        } catch (DateTimeParseException e) {
            throw ErreurMetier.invalide("Date invalide : " + texte);
        }
    }

    private static StatutTournee statut(String texte) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        try {
            return StatutTournee.fromValue(texte);
        } catch (IllegalArgumentException e) {
            throw ErreurMetier.invalide("Statut inconnu : " + texte);
        }
    }
}
