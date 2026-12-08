package tn.oliveconnect.api;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;

import tn.oliveconnect.api.securite.ProfilsAutorises;
import tn.oliveconnect.api.securite.SessionUtilisateur;
import tn.oliveconnect.comptes.DemandeConnexion;
import tn.oliveconnect.comptes.GestionnaireComptes;
import tn.oliveconnect.comptes.Session;
import tn.oliveconnect.comptes.Utilisateur;
import tn.oliveconnect.xml.RapportValidation;
import tn.oliveconnect.xml.SerialiseurXML;
import tn.oliveconnect.xml.ValidateurXSD;

/**
 * UC24 « S'authentifier » (IApiRest) : écran E04 -> GestionnaireComptes.authentifier.
 * <ul>
 *   <li>POST   /api/sessions          &lt;demandeConnexion&gt; -> 200 &lt;session&gt; | 400 | 401 | 403</li>
 *   <li>GET    /api/sessions/courante  -> 200 &lt;session&gt; | 401</li>
 *   <li>DELETE /api/sessions/courante  -> 204</li>
 * </ul>
 */
@Path("sessions")
@RequestScoped
public class SessionsResource {

    private static final ValidateurXSD VALIDATEUR = new ValidateurXSD();

    @Inject
    GestionnaireComptes gestionnaire;

    @Context
    HttpServletRequest requete;

    private final SerialiseurXML serialiseur = new SerialiseurXML();

    @POST
    @Consumes(MediaType.APPLICATION_XML)
    @Produces(MediaType.APPLICATION_XML)
    public Response ouvrir(String document) {
        // Tout document reçu est validé par XSD avant d'être utilisé (Partie 3 §2.3)
        RapportValidation r = VALIDATEUR.valider(document, "demandeConnexion");
        if (!r.valide()) {
            return Reponses.erreur(Status.BAD_REQUEST, "Champ obligatoire", r.erreurs());
        }
        DemandeConnexion demande = serialiseur.deserialiser(document, DemandeConnexion.class);
        Utilisateur compte = gestionnaire.authentifier(demande.getIdentifiant(), demande.getMotDePasse());
        SessionUtilisateur session = SessionUtilisateur.de(compte);
        session.ouvrir(requete);
        return Response.ok(xml(session)).build();
    }

    @GET
    @Path("courante")
    @Produces(MediaType.APPLICATION_XML)
    @ProfilsAutorises
    public Session courante() {
        return xml(SessionUtilisateur.courante(requete));
    }

    @DELETE
    @Path("courante")
    public Response fermer() {
        SessionUtilisateur.fermer(requete);
        return Response.noContent().build();
    }

    private static Session xml(SessionUtilisateur s) {
        Session x = new Session();
        x.setCompte(s.compte());
        return x;
    }
}
