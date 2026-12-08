package tn.oliveconnect.api;

import java.io.StringReader;
import java.util.List;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import org.xml.sax.InputSource;

import tn.oliveconnect.api.securite.SessionUtilisateur;
import tn.oliveconnect.commun.Confirmation;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.xml.RapportValidation;
import tn.oliveconnect.xml.SerialiseurXML;
import tn.oliveconnect.xml.ValidateurXSD;

/**
 * Outils communs des ressources REST : tout document reçu est validé par XSD avant d'être désérialisé
 * (Partie 3 §2.3) ; toute réponse est un document XML produit par JAXB.
 * [D] Les réponses sont sérialisées par SerialiseurXML (même code que pour BaseX) plutôt que par le fournisseur
 * JAXB de JAX-RS : un seul comportement pour les JAXBElement, les choix (UneRessource) et les dates.
 */
public final class Xml {

    /** [D] Message affiché quand un document est rejeté par le schéma (les détails donnent les erreurs XSD). */
    public static final String SAISIE_INVALIDE = "Saisie invalide";

    private static final ValidateurXSD VALIDATEUR = new ValidateurXSD();
    private static final SerialiseurXML SERIALISEUR = new SerialiseurXML();

    private Xml() {
    }

    /** Valide puis désérialise un document dont la racine est {@code racine}. */
    public static <T> T lire(String document, String racine, Class<T> type) {
        valider(document, racine);
        return SERIALISEUR.deserialiser(document, type);
    }

    public static void valider(String document, String racine) {
        if (document == null || document.isBlank()) {
            throw new ErreurMetier(ErreurMetier.Nature.INVALIDE, SAISIE_INVALIDE, List.of("Document vide"));
        }
        RapportValidation r = VALIDATEUR.valider(document, racine);
        if (!r.valide()) {
            throw new ErreurMetier(ErreurMetier.Nature.INVALIDE, SAISIE_INVALIDE, r.erreurs());
        }
    }

    /**
     * Valeur d'un élément de type simple (par exemple &lt;motif&gt;) après validation.
     * [D] Un élément vide (ou pas de document) donne "" : le composant métier répond alors avec le message des
     * maquettes (« Motif obligatoire », « Décision obligatoire ») plutôt qu'avec le rapport XSD.
     */
    public static String texte(String document, String racine) {
        if (document == null || document.isBlank()) {
            return "";
        }
        String valeur;
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            valeur = f.newDocumentBuilder().parse(new InputSource(new StringReader(document)))
                    .getDocumentElement().getTextContent().trim();
        } catch (Exception e) {
            throw new ErreurMetier(ErreurMetier.Nature.INVALIDE, SAISIE_INVALIDE, List.of(String.valueOf(e.getMessage())));
        }
        if (!valeur.isEmpty()) {
            valider(document, racine);
        }
        return valeur;
    }

    /** 200 avec le document XML de {@code racineJaxb} (élément racine ou JAXBElement). */
    public static Response ok(Object racineJaxb) {
        return Response.ok(SERIALISEUR.serialiser(racineJaxb), MediaType.APPLICATION_XML_TYPE).build();
    }

    public static Response cree(Object racineJaxb) {
        return Response.status(Response.Status.CREATED).type(MediaType.APPLICATION_XML_TYPE)
                .entity(SERIALISEUR.serialiser(racineJaxb)).build();
    }

    /** Document &lt;confirmation&gt; : message des maquettes, identifiant de l'objet concerné, détails. */
    public static Response confirmation(String message, String id, List<String> details) {
        Confirmation c = new Confirmation();
        c.setMessage(message);
        c.setId(id);
        c.getDetail().addAll(details);
        return ok(c);
    }

    public static Response confirmation(String message, String id) {
        return confirmation(message, id, List.of());
    }

    /** Compte connecté (les ressources annotées @ProfilsAutorises sont déjà filtrées). */
    public static SessionUtilisateur session(HttpServletRequest requete) {
        SessionUtilisateur s = SessionUtilisateur.courante(requete);
        if (s == null) {
            throw new ErreurMetier(ErreurMetier.Nature.NON_AUTHENTIFIE, "Connexion requise");
        }
        return s;
    }
}
