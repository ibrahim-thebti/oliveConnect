package tn.oliveconnect.api;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Consumes;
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
import tn.oliveconnect.comptes.ChangementProfil;
import tn.oliveconnect.comptes.GestionnaireComptes;
import tn.oliveconnect.comptes.NouveauCompte;
import tn.oliveconnect.comptes.ObjectFactory;
import tn.oliveconnect.comptes.Profil;

/**
 * UC21 « Gérer les comptes et les droits » (E23), Administrateur :
 * <ul>
 *   <li>GET  /api/comptes                              -> &lt;comptes&gt; (comptes et demandes en attente)</li>
 *   <li>GET  /api/comptes/demandes/{id}                -> &lt;demandeInscription&gt;</li>
 *   <li>POST /api/comptes/demandes/{id}/acceptation    -> &lt;compteCree&gt; (identifiant et mot de passe provisoire)</li>
 *   <li>POST /api/comptes/demandes/{id}/refus &lt;motif&gt;   -> &lt;confirmation&gt; | 400 « Motif obligatoire »</li>
 *   <li>POST /api/comptes &lt;nouveauCompte&gt;              -> &lt;compteCree&gt; « Compte créé » | 409 « Identifiant déjà utilisé »</li>
 *   <li>POST /api/comptes/{id}/desactivation           -> « Compte désactivé »</li>
 *   <li>POST /api/comptes/{id}/reactivation            -> « Compte réactivé »</li>
 *   <li>PUT  /api/comptes/{id}/profil &lt;changementProfil&gt; -> « Profil modifié »</li>
 * </ul>
 */
@Path("comptes")
@RequestScoped
@Produces(MediaType.APPLICATION_XML)
@ProfilsAutorises(Profil.ADMINISTRATEUR)
public class ComptesResource {

    private static final ObjectFactory FABRIQUE = new ObjectFactory();

    @Inject
    GestionnaireComptes comptes;
    @Context
    HttpServletRequest requete;

    @GET
    public Response lister() {
        return Xml.ok(comptes.listerComptesEtDemandes());
    }

    @GET
    @Path("demandes/{id}")
    public Response demande(@PathParam("id") String id) {
        return Xml.ok(FABRIQUE.createDemandeInscription(comptes.consulterDemande(id)));
    }

    @POST
    @Path("demandes/{id}/acceptation")
    public Response accepter(@PathParam("id") String id) {
        return Xml.ok(comptes.accepterDemande(id));
    }

    @POST
    @Path("demandes/{id}/refus")
    @Consumes(MediaType.APPLICATION_XML)
    public Response refuser(@PathParam("id") String id, String document) {
        comptes.refuserDemande(id, Xml.texte(document, "motif"));
        return Xml.confirmation("Demande refusée", id);
    }

    @POST
    @Consumes(MediaType.APPLICATION_XML)
    public Response creer(String document) {
        return Xml.ok(comptes.creerCompte(Xml.lire(document, "nouveauCompte", NouveauCompte.class)));
    }

    @POST
    @Path("{id}/desactivation")
    public Response desactiver(@PathParam("id") String id) {
        comptes.desactiverCompte(id, Xml.session(requete).id());
        return Xml.confirmation("Compte désactivé", id);
    }

    @POST
    @Path("{id}/reactivation")
    public Response reactiver(@PathParam("id") String id) {
        comptes.reactiverCompte(id);
        return Xml.confirmation("Compte réactivé", id);
    }

    @PUT
    @Path("{id}/profil")
    @Consumes(MediaType.APPLICATION_XML)
    public Response changerProfil(@PathParam("id") String id, String document) {
        ChangementProfil c = Xml.lire(document, "changementProfil", ChangementProfil.class);
        comptes.modifierProfil(id, c.getProfil(), Xml.session(requete).id());
        return Xml.confirmation("Profil modifié", id);
    }
}
