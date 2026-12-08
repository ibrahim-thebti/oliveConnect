package tn.oliveconnect.api;

import java.util.List;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;

import tn.oliveconnect.api.securite.ProfilsAutorises;
import tn.oliveconnect.commun.Parametres;
import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.donnees.Configuration;
import tn.oliveconnect.echanges.DocumentXML;
import tn.oliveconnect.echanges.GestionnaireEchangesXML;
import tn.oliveconnect.echanges.ImportPeriodique;
import tn.oliveconnect.echanges.Journal;
import tn.oliveconnect.echanges.ObjectFactory;
import tn.oliveconnect.parametres.GestionnaireParametres;
import tn.oliveconnect.suivi.GestionnaireSuivi;

/**
 * Administration et supervision :
 * <ul>
 *   <li>UC22 (E24) GET /api/parametres (tout connecté) ; PUT /api/parametres &lt;parametres&gt; (Administrateur)</li>
 *   <li>UC13 (E15) GET /api/suivi?debut=&amp;fin=&amp;verger=&amp;tournee= -> &lt;tableauBord&gt; ;
 *       GET /api/suivi/rapport -> document XML exporté (« Rapport XML généré »)</li>
 *   <li>UC23 (E25) GET /api/echanges -> &lt;journal&gt; ; GET /api/echanges/{id} -> &lt;documentXML&gt; (contenu
 *       et rapport) ; POST /api/echanges/imports?source=meteo|pressoir ; POST /api/echanges/referentiels
 *       &lt;referentiels&gt; ; GET /api/echanges/exports/{referentiels|bilan}</li>
 *   <li>UC26 POST /api/echanges/documents (système externe, en-tête X-Cle-Systeme) -> &lt;documentXML&gt;</li>
 * </ul>
 */
@Path("")
@RequestScoped
@Produces(MediaType.APPLICATION_XML)
public class AdministrationResource {

    private static final ObjectFactory FABRIQUE = new ObjectFactory();

    @Inject
    GestionnaireParametres parametres;
    @Inject
    GestionnaireSuivi suivi;
    @Inject
    GestionnaireEchangesXML echanges;
    @Inject
    ImportPeriodique importPeriodique;
    @Context
    HttpServletRequest requete;

    // ----------------------------------------------------------------------------------------- UC22

    @GET
    @Path("parametres")
    @ProfilsAutorises
    public Response parametres() {
        return Xml.ok(parametres.parametres());
    }

    @PUT
    @Path("parametres")
    @Consumes(MediaType.APPLICATION_XML)
    @ProfilsAutorises(Profil.ADMINISTRATEUR)
    public Response modifierParametres(String document) {
        Parametres p = Xml.lire(document, "parametres", Parametres.class);
        parametres.modifier(p, DemandesResource.nom(Xml.session(requete)));
        return Xml.confirmation("Paramètres enregistrés", null);
    }

    // ----------------------------------------------------------------------------------------- UC13

    @GET
    @Path("suivi")
    @ProfilsAutorises({Profil.RESPONSABLE_COLLECTE, Profil.ADMINISTRATEUR})
    public Response tableauBord(@QueryParam("debut") String debut, @QueryParam("fin") String fin,
            @QueryParam("verger") String verger, @QueryParam("tournee") String tournee) {
        return Xml.ok(suivi.tableauBord(TourneesResource.date(debut), TourneesResource.date(fin), vide(verger),
                vide(tournee)));
    }

    /** E15 « Exporter le rapport (XML) » : document validé par XSD et journalisé (UC26). */
    @GET
    @Path("suivi/rapport")
    @ProfilsAutorises({Profil.RESPONSABLE_COLLECTE, Profil.ADMINISTRATEUR})
    public Response rapport(@QueryParam("debut") String debut, @QueryParam("fin") String fin,
            @QueryParam("verger") String verger, @QueryParam("tournee") String tournee) {
        GestionnaireEchangesXML.Produit p = echanges.produire(suivi.tableauBord(TourneesResource.date(debut),
                TourneesResource.date(fin), vide(verger), vide(tournee)), "tableauBord",
                tn.oliveconnect.echanges.Sens.EXPORT);
        return fichier(p, "rapport-campagne.xml");
    }

    // ----------------------------------------------------------------------------------------- UC23

    @GET
    @Path("echanges")
    @ProfilsAutorises(Profil.ADMINISTRATEUR)
    public Response journal() {
        Journal j = new Journal();
        j.getDocumentXML().addAll(echanges.journal());
        return Xml.ok(j);
    }

    @GET
    @Path("echanges/{id}")
    @ProfilsAutorises(Profil.ADMINISTRATEUR)
    public Response document(@PathParam("id") String id) {
        return Xml.ok(FABRIQUE.createDocumentXML(echanges.document(id)));
    }

    @POST
    @Path("echanges/imports")
    @ProfilsAutorises(Profil.ADMINISTRATEUR)
    public Response importer(@QueryParam("source") String source) {
        List<DocumentXML> rapport;
        int bordereaux = 0;
        if (source == null || source.isBlank()) {
            // [D] Le rapport ne porte que sur les documents de ce cycle, pas sur tout le journal
            ImportPeriodique.Cycle c = importPeriodique.cycle();
            rapport = c.documents();
            bordereaux = c.bordereaux();
        } else {
            rapport = echanges.importer(source);
        }
        Journal j = new Journal();
        long invalides = rapport.stream().filter(d -> !d.isValide()).count();
        String message = invalides == 0 ? "Document valide : données chargées"
                : "Document invalide : non chargé (voir le rapport)";
        if (bordereaux > 0) {
            message += " ; " + bordereaux + " bordereau(x) retransmis au pressoir";
        }
        j.setMessage(message);
        j.getDocumentXML().addAll(rapport);
        return Xml.ok(j);
    }

    @POST
    @Path("echanges/referentiels")
    @Consumes(MediaType.APPLICATION_XML)
    @ProfilsAutorises(Profil.ADMINISTRATEUR)
    public Response importerReferentiels(String document) {
        DocumentXML d = echanges.importerReferentiels(document);
        Journal j = new Journal();
        j.setMessage(d.isValide() ? "Document valide : données chargées"
                : "Document invalide : non chargé (voir le rapport)");
        j.getDocumentXML().add(d);
        return Xml.ok(j);
    }

    @GET
    @Path("echanges/exports/{type}")
    @ProfilsAutorises(Profil.ADMINISTRATEUR)
    public Response exporter(@PathParam("type") String type) {
        return fichier(echanges.exporter(type), type + ".xml");
    }

    /**
     * UC26 : document poussé par un système externe (service météo / capteurs, système du pressoir).
     * [D] Pas de session : authentification par clé partagée (en-tête X-Cle-Systeme, OLIVECONNECT_CLE_SYSTEMES).
     */
    @POST
    @Path("echanges/documents")
    @Consumes(MediaType.APPLICATION_XML)
    public Response recevoir(@HeaderParam("X-Cle-Systeme") String cle, @QueryParam("source") String source,
            String document) {
        if (cle == null || !cle.equals(Configuration.cleSystemes())) {
            return Reponses.erreur(Status.UNAUTHORIZED, "Système non reconnu");
        }
        String origine = "pressoir".equals(source) ? GestionnaireEchangesXML.SOURCE_PRESSOIR
                : GestionnaireEchangesXML.SOURCE_METEO;
        DocumentXML d = echanges.recevoir(document, origine);
        d.setContenu(null);
        return Response.status(d.isValide() ? Status.OK : Status.BAD_REQUEST).type(MediaType.APPLICATION_XML_TYPE)
                .entity(new tn.oliveconnect.xml.SerialiseurXML().serialiser(FABRIQUE.createDocumentXML(d))).build();
    }

    private static Response fichier(GestionnaireEchangesXML.Produit p, String nom) {
        if (!p.valide()) {
            return Reponses.erreur(Status.INTERNAL_SERVER_ERROR, "Document invalide : non chargé (voir le rapport)",
                    p.document().getErreur());
        }
        return Response.ok(p.xml(), MediaType.APPLICATION_XML_TYPE)
                .header("Content-Disposition", "attachment; filename=\"" + nom + "\"")
                .header("X-Message", "Export XML genere").build();
    }

    private static String vide(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
