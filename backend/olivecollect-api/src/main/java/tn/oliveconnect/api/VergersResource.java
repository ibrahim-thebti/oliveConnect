package tn.oliveconnect.api;

import java.util.List;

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
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import tn.oliveconnect.api.securite.ProfilsAutorises;
import tn.oliveconnect.api.securite.SessionUtilisateur;
import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.vergers.DemandePosition;
import tn.oliveconnect.vergers.GestionnaireVergers;
import tn.oliveconnect.vergers.ObjectFactory;
import tn.oliveconnect.vergers.ServiceGeolocalisation;
import tn.oliveconnect.vergers.Verger;
import tn.oliveconnect.vergers.Vergers;

/**
 * UC04 « Gérer ses vergers » (E05, E06) et UC25 « Géolocaliser le verger » :
 * <ul>
 *   <li>GET    /api/vergers                 -> &lt;vergers&gt; (les siens ; tous pour l'intranet)</li>
 *   <li>GET    /api/vergers/{id}            -> &lt;verger&gt;</li>
 *   <li>POST   /api/vergers &lt;verger&gt;        -> &lt;confirmation&gt; « Verger enregistré »</li>
 *   <li>PUT    /api/vergers/{id} &lt;verger&gt;   -> &lt;confirmation&gt;</li>
 *   <li>DELETE /api/vergers/{id}            -> &lt;confirmation&gt; | 409 « Suppression impossible : récolte en cours »</li>
 *   <li>POST   /api/vergers/geolocalisation &lt;demandePosition&gt; -> &lt;positionProposee&gt;</li>
 * </ul>
 * [D] Saisie pour le compte d'un agriculteur (application intranet) : Responsable de collecte et Administrateur
 * voient tous les vergers et indiquent idAgriculteur dans le document.
 */
@Path("vergers")
@RequestScoped
@Produces(MediaType.APPLICATION_XML)
@ProfilsAutorises({Profil.AGRICULTEUR, Profil.RESPONSABLE_COLLECTE, Profil.ADMINISTRATEUR})
public class VergersResource {

    private static final ObjectFactory FABRIQUE = new ObjectFactory();

    @Inject
    GestionnaireVergers vergers;
    @Inject
    ServiceGeolocalisation geolocalisation;
    @Context
    HttpServletRequest requete;

    @GET
    public Response lister() {
        SessionUtilisateur s = Xml.session(requete);
        Vergers v = new Vergers();
        v.getVerger().addAll(agriculteur(s) ? vergers.rechercherParProprietaire(s.id()) : vergers.tous());
        return Xml.ok(v);
    }

    @GET
    @Path("{id}")
    public Response lire(@PathParam("id") String id) {
        SessionUtilisateur s = Xml.session(requete);
        Verger v = agriculteur(s) ? vergers.sonVerger(id, s.id())
                : vergers.verger(id).orElseThrow(() -> new ErreurMetier(ErreurMetier.Nature.INTROUVABLE, "Verger introuvable"));
        return Xml.ok(FABRIQUE.createVerger(v));
    }

    @POST
    @Consumes(MediaType.APPLICATION_XML)
    public Response creer(String document) {
        SessionUtilisateur s = Xml.session(requete);
        Verger saisie = Xml.lire(document, "verger", Verger.class);
        String proprietaire = agriculteur(s) ? s.id() : saisie.getIdAgriculteur();
        if (proprietaire == null) {
            throw ErreurMetier.invalide("Agriculteur obligatoire");
        }
        Verger v = vergers.creer(saisie, proprietaire);
        return Xml.confirmation("Verger enregistré", v.getId());
    }

    @PUT
    @Path("{id}")
    @Consumes(MediaType.APPLICATION_XML)
    public Response modifier(@PathParam("id") String id, String document) {
        SessionUtilisateur s = Xml.session(requete);
        Verger saisie = Xml.lire(document, "verger", Verger.class);
        Verger v = vergers.modifier(id, saisie, agriculteur(s) ? s.id() : null);
        return Xml.confirmation("Verger enregistré", v.getId());
    }

    @DELETE
    @Path("{id}")
    public Response supprimer(@PathParam("id") String id) {
        SessionUtilisateur s = Xml.session(requete);
        vergers.supprimer(id, agriculteur(s) ? s.id() : null);
        return Xml.confirmation("Verger supprimé", id);
    }

    /** UC25 : position GPS proposée, sinon position d'un verger de l'agriculteur (E1 de UC25). */
    @POST
    @Path("geolocalisation")
    @Consumes(MediaType.APPLICATION_XML)
    public Response geolocaliser(String document) {
        SessionUtilisateur s = Xml.session(requete);
        DemandePosition d = Xml.lire(document, "demandePosition", DemandePosition.class);
        List<Verger> candidats = agriculteur(s) ? vergers.rechercherParProprietaire(s.id()) : vergers.tous();
        var p = geolocalisation.proposerPosition(d, candidats);
        if (p == null) {
            // UC25 E1 : ni GPS ni verger connu -> l'agriculteur place le verger sur la carte
            throw ErreurMetier.invalide("Position GPS indisponible : placez le verger sur la carte");
        }
        return Xml.ok(p);
    }

    private static boolean agriculteur(SessionUtilisateur s) {
        return s.profil() == Profil.AGRICULTEUR;
    }
}
