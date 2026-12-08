package tn.oliveconnect.api;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import tn.oliveconnect.api.securite.SessionUtilisateur;
import tn.oliveconnect.collectes.ServiceCarte;
import tn.oliveconnect.collectes.StatutRecolte;
import tn.oliveconnect.comptes.DemandeInscription;
import tn.oliveconnect.comptes.GestionnaireComptes;
import tn.oliveconnect.comptes.NouvelleInscription;
import tn.oliveconnect.metier.ErreurMetier;

/**
 * Accès sans connexion (acteur Visiteur, 2.2) :
 * <ul>
 *   <li>GET  /api/public/accueil                         -> &lt;accueil&gt; (UC02, E01, aide des écrans)</li>
 *   <li>GET  /api/public/carte?maturite=&amp;variete=&amp;statut= -> &lt;carteVergers&gt; (UC01, E02 ; vue enrichie si connecté)</li>
 *   <li>POST /api/public/inscriptions &lt;nouvelleInscription&gt; -> &lt;confirmation&gt; (UC03, E03)</li>
 * </ul>
 */
@Path("public")
@RequestScoped
@Produces(MediaType.APPLICATION_XML)
public class PublicResource {

    @Inject
    ServiceCarte carte;
    @Inject
    GestionnaireComptes comptes;
    @Context
    HttpServletRequest requete;

    @GET
    @Path("accueil")
    public Response accueil() {
        return Xml.ok(carte.accueil());
    }

    @GET
    @Path("carte")
    public Response carte(@QueryParam("maturite") Integer maturite, @QueryParam("variete") String variete,
            @QueryParam("statut") String statut) {
        StatutRecolte s = null;
        if (statut != null && !statut.isBlank()) {
            try {
                s = StatutRecolte.fromValue(statut);
            } catch (IllegalArgumentException e) {
                throw ErreurMetier.invalide("Statut inconnu : " + statut);
            }
        }
        if (maturite != null && (maturite < 0 || maturite > 100)) {
            throw ErreurMetier.invalide("Niveau de maturité invalide");
        }
        SessionUtilisateur session = SessionUtilisateur.courante(requete);
        return Xml.ok(carte.carte(new ServiceCarte.Filtres(maturite, variete == null || variete.isBlank() ? null : variete, s),
                session == null ? null : session.id(), session == null ? null : session.profil()));
    }

    @POST
    @Path("inscriptions")
    @Consumes(MediaType.APPLICATION_XML)
    public Response inscrire(String document) {
        NouvelleInscription saisie = Xml.lire(document, "nouvelleInscription", NouvelleInscription.class);
        DemandeInscription d = comptes.demanderInscription(saisie);
        return Xml.confirmation("Demande enregistrée : vous serez informé après validation", d.getId());
    }
}
