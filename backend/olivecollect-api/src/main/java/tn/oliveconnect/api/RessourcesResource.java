package tn.oliveconnect.api;

import java.util.List;
import java.util.Set;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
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
import tn.oliveconnect.collectes.Tournees;
import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.ressources.Approvisionnement;
import tn.oliveconnect.ressources.Benne;
import tn.oliveconnect.ressources.GestionnaireRessources;
import tn.oliveconnect.ressources.Materiel;
import tn.oliveconnect.ressources.ObjectFactory;
import tn.oliveconnect.ressources.OuvrierSaisonnier;
import tn.oliveconnect.ressources.Periode;
import tn.oliveconnect.ressources.Ressource;
import tn.oliveconnect.ressources.Ressources;
import tn.oliveconnect.ressources.Tracteur;
import tn.oliveconnect.ressources.TypeRessource;
import tn.oliveconnect.ressources.TourneesImpactees;

/**
 * Composant « Ressources » (Responsable logistique ; affectations et calendrier aussi pour le Responsable de
 * collecte, maquettes E18 / E19) :
 * <ul>
 *   <li>UC15 (E17) GET /api/ressources?type= ; GET /api/ressources/{code} ; POST /api/ressources
 *       &lt;ouvrier|tracteur|benne|materiel&gt; ; PUT /api/ressources/{code} ;
 *       POST /api/ressources/{code}/indisponibilites &lt;indisponibilite&gt; -> &lt;tourneesImpactees&gt;</li>
 *   <li>UC16 (E18) GET /api/ressources/affectations -> &lt;tournees&gt; planifiées ;
 *       GET /api/ressources/affectations/{idTournee} -> &lt;besoinsTournee&gt; ;
 *       POST|DELETE /api/ressources/affectations/{idTournee}/{code} -> &lt;affectationConfirmee&gt; ;
 *       POST /api/ressources/affectations/{idTournee}/validation -> &lt;confirmation&gt;</li>
 *   <li>UC17 (E19) GET /api/ressources/calendrier?semaine=AAAA-MM-JJ&amp;type= -> &lt;calendrier&gt;</li>
 *   <li>UC18 (E20) GET /api/ressources/approvisionnements ; POST /api/ressources/approvisionnements
 *       &lt;approvisionnement&gt; ; POST /api/ressources/approvisionnements/{id}/reception</li>
 * </ul>
 */
@Path("ressources")
@RequestScoped
@Produces(MediaType.APPLICATION_XML)
@ProfilsAutorises(Profil.RESPONSABLE_LOGISTIQUE)
public class RessourcesResource {

    private static final ObjectFactory FABRIQUE = new ObjectFactory();
    private static final Set<String> RACINES = Set.of("ouvrier", "tracteur", "benne", "materiel");

    @Inject
    GestionnaireRessources ressources;

    // ---------------------------------------------------------------------------------------------- UC15

    @GET
    @ProfilsAutorises({Profil.RESPONSABLE_LOGISTIQUE, Profil.RESPONSABLE_COLLECTE, Profil.CHEF_EQUIPE,
            Profil.RESPONSABLE_PRESSOIR})
    public Response lister(@QueryParam("type") String type) {
        Ressources r = new Ressources();
        r.getUneRessource().addAll(ressources.ressources(type(type)));
        return Xml.ok(r);
    }

    @GET
    @Path("{code}")
    @ProfilsAutorises({Profil.RESPONSABLE_LOGISTIQUE, Profil.RESPONSABLE_COLLECTE, Profil.CHEF_EQUIPE,
            Profil.RESPONSABLE_PRESSOIR})
    public Response lire(@PathParam("code") String code) {
        return Xml.ok(element(ressources.ressource(code)));
    }

    @POST
    @Consumes(MediaType.APPLICATION_XML)
    public Response ajouter(String document) {
        Ressource r = ressources.ajouter(lireRessource(document));
        return Xml.confirmation("Ressource enregistrée", r.getCode());
    }

    @PUT
    @Path("{code}")
    @Consumes(MediaType.APPLICATION_XML)
    public Response modifier(@PathParam("code") String code, String document) {
        Ressource r = ressources.modifier(code, lireRessource(document));
        return Xml.confirmation("Ressource enregistrée", r.getCode());
    }

    @POST
    @Path("{code}/indisponibilites")
    @Consumes(MediaType.APPLICATION_XML)
    public Response indisponible(@PathParam("code") String code, String document) {
        Periode p = Xml.lire(document, "indisponibilite", Periode.class);
        TourneesImpactees t = ressources.declarerIndisponible(code, p);
        return Xml.ok(t);
    }

    // ---------------------------------------------------------------------------------------------- UC16

    @GET
    @Path("affectations")
    @ProfilsAutorises({Profil.RESPONSABLE_LOGISTIQUE, Profil.RESPONSABLE_COLLECTE})
    public Response tourneesPlanifiees() {
        Tournees t = new Tournees();
        t.getTournee().addAll(ressources.tourneesPlanifiees());
        return Xml.ok(t);
    }

    @GET
    @Path("affectations/{idTournee}")
    @ProfilsAutorises({Profil.RESPONSABLE_LOGISTIQUE, Profil.RESPONSABLE_COLLECTE})
    public Response besoins(@PathParam("idTournee") String idTournee) {
        return Xml.ok(ressources.besoinsTournee(idTournee));
    }

    @POST
    @Path("affectations/{idTournee}/validation")
    @ProfilsAutorises({Profil.RESPONSABLE_LOGISTIQUE, Profil.RESPONSABLE_COLLECTE})
    public Response valider(@PathParam("idTournee") String idTournee) {
        return Xml.confirmation(ressources.validerAffectations(idTournee), idTournee);
    }

    @POST
    @Path("affectations/{idTournee}/{code}")
    @ProfilsAutorises({Profil.RESPONSABLE_LOGISTIQUE, Profil.RESPONSABLE_COLLECTE})
    public Response affecter(@PathParam("idTournee") String idTournee, @PathParam("code") String code) {
        return Xml.ok(ressources.affecter(idTournee, code));
    }

    @DELETE
    @Path("affectations/{idTournee}/{code}")
    @ProfilsAutorises({Profil.RESPONSABLE_LOGISTIQUE, Profil.RESPONSABLE_COLLECTE})
    public Response retirer(@PathParam("idTournee") String idTournee, @PathParam("code") String code) {
        return Xml.ok(ressources.retirer(idTournee, code));
    }

    // ---------------------------------------------------------------------------------------------- UC17

    @GET
    @Path("calendrier")
    @ProfilsAutorises({Profil.RESPONSABLE_LOGISTIQUE, Profil.RESPONSABLE_COLLECTE})
    public Response calendrier(@QueryParam("semaine") String semaine, @QueryParam("type") String type) {
        return Xml.ok(ressources.calendrier(TourneesResource.date(semaine), type(type)));
    }

    // ---------------------------------------------------------------------------------------------- UC18

    @GET
    @Path("approvisionnements")
    public Response approvisionnements() {
        return Xml.ok(ressources.approvisionnements());
    }

    @POST
    @Path("approvisionnements")
    @Consumes(MediaType.APPLICATION_XML)
    public Response prevoir(String document) {
        Approvisionnement a = ressources.creerApprovisionnement(
                Xml.lire(document, "approvisionnement", Approvisionnement.class));
        return Xml.confirmation("Approvisionnement prévu", a.getId());
    }

    @POST
    @Path("approvisionnements/{id}/reception")
    public Response recevoir(@PathParam("id") String id) {
        ressources.confirmerReception(id);
        return Xml.confirmation("Stock mis à jour", id);
    }

    // --------------------------------------------------------------------------------------------- outils

    private static Ressource lireRessource(String document) {
        Xml.valider(document, null);
        String racine = tn.oliveconnect.echanges.GestionnaireEchangesXML.racine(document);
        if (!RACINES.contains(racine)) {
            throw new ErreurMetier(ErreurMetier.Nature.INVALIDE, Xml.SAISIE_INVALIDE,
                    List.of("Élément racine « " + racine + " » : ouvrier, tracteur, benne ou materiel attendu."));
        }
        return Xml.lire(document, racine, Ressource.class);
    }

    static Object element(Ressource r) {
        if (r instanceof OuvrierSaisonnier o) {
            return FABRIQUE.createOuvrier(o);
        } else if (r instanceof Tracteur t) {
            return FABRIQUE.createTracteur(t);
        } else if (r instanceof Benne b) {
            return FABRIQUE.createBenne(b);
        }
        return FABRIQUE.createMateriel((Materiel) r);
    }

    private static TypeRessource type(String texte) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        try {
            return TypeRessource.fromValue(texte);
        } catch (IllegalArgumentException e) {
            throw ErreurMetier.invalide("Type de ressource inconnu : " + texte);
        }
    }
}
