package tn.oliveconnect.donnees;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import jakarta.enterprise.context.ApplicationScoped;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

import tn.oliveconnect.xml.RapportValidation;
import tn.oliveconnect.xml.ValidateurXSD;

/**
 * Composant « Accès aux données XML » (3.2) : réalise IEntrepotXML avec l'API REST de BaseX (IRestBaseX),
 * sur le réseau local (chemin « HTTP REST / XQuery » de la 3.1).
 * <p>
 * Seuls des documents valides sont enregistrés : la base ne contient que des documents conformes aux XSD
 * (cohérence données persistées / documents XML, Partie 3 §2.6).
 */
@ApplicationScoped
public class EntrepotBaseX implements EntrepotXML {

    private static final Logger LOG = Logger.getLogger(EntrepotBaseX.class.getName());
    private static final String REST_NS = "http://basex.org/rest";

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ValidateurXSD validateur = new ValidateurXSD();

    @Override
    public void enregistrer(String collection, String identifiant, String document) {
        RapportValidation r = validateur.valider(document, null);
        if (!r.valide()) {
            throw new ErreurDonnees("Document refusé par les schémas XSD : " + r.texte());
        }
        HttpRequest requete = base(chemin(collection, identifiant))
                .header("Content-Type", "application/xml; charset=UTF-8")
                .PUT(HttpRequest.BodyPublishers.ofString(document, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> rep = envoyer(requete);
        if (rep.statusCode() / 100 != 2) {
            throw new ErreurDonnees("BaseX a refusé l'enregistrement (" + rep.statusCode() + ") : " + rep.body());
        }
    }

    @Override
    public Optional<String> lire(String collection, String identifiant) {
        HttpResponse<String> rep = envoyer(base(chemin(collection, identifiant)).GET().build());
        if (rep.statusCode() == 404) {
            return Optional.empty();
        }
        if (rep.statusCode() / 100 != 2) {
            throw new ErreurDonnees("Lecture impossible (" + rep.statusCode() + ") : " + rep.body());
        }
        // BaseX 13 répond 200 avec un listing vide <rest:database/> pour un document absent, et non 404
        if (estListingBaseX(rep.body())) {
            return Optional.empty();
        }
        return Optional.of(rep.body());
    }

    static boolean estListingBaseX(String corps) {
        String s = corps.strip();
        if (s.startsWith("<?xml")) {
            int fin = s.indexOf("?>");
            s = fin < 0 ? s : s.substring(fin + 2).strip();
        }
        int finBalise = s.indexOf('>');
        String balise = finBalise < 0 ? s : s.substring(0, finBalise);
        return (balise.startsWith("<database ") || balise.startsWith("<rest:database ")) && balise.contains(REST_NS);
    }

    private static final String LISTER = """
            declare variable $base external;
            declare variable $collection external;
            db:get($base, $collection)/*""";

    @Override
    public List<String> lister(String collection) {
        segment(collection);
        return interroger(LISTER, Map.of("base", Configuration.nomBase(), "collection", collection + "/"));
    }

    @Override
    public void supprimer(String collection, String identifiant) {
        HttpResponse<String> rep = envoyer(base(chemin(collection, identifiant)).DELETE().build());
        if (rep.statusCode() / 100 != 2 && rep.statusCode() != 404) {
            throw new ErreurDonnees("Suppression impossible (" + rep.statusCode() + ") : " + rep.body());
        }
    }

    @Override
    public List<String> interroger(String requeteXQuery, Map<String, String> variables) {
        HttpRequest requete = base("")
                .header("Content-Type", "application/xml; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(corpsRequete(requeteXQuery, variables), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> rep = envoyer(requete);
        if (rep.statusCode() / 100 != 2) {
            throw new ErreurDonnees("Requête XQuery refusée (" + rep.statusCode() + ") : " + rep.body());
        }
        return elements(rep.body());
    }

    @Override
    public boolean disponible() {
        try {
            return envoyer(base("").GET().build()).statusCode() / 100 == 2;
        } catch (ErreurDonnees e) {
            return false;
        }
    }

    // ----------------------------------------------------------------------------------------- outils

    private HttpRequest.Builder base(String suite) {
        String mdp = Configuration.motDePasseBaseX();
        if (mdp.isEmpty()) {
            throw new ErreurDonnees("Mot de passe BaseX absent : définir OLIVECONNECT_BASEX_MOT_DE_PASSE.");
        }
        String jeton = Base64.getEncoder().encodeToString(
                (Configuration.utilisateurBaseX() + ":" + mdp).getBytes(StandardCharsets.UTF_8));
        return HttpRequest.newBuilder(URI.create(Configuration.urlBaseX() + "/" + Configuration.nomBase() + suite))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Basic " + jeton);
    }

    private static String chemin(String collection, String identifiant) {
        return "/" + segment(collection) + "/" + segment(identifiant) + ".xml";
    }

    /** Un segment de chemin : lettres, chiffres, tiret et souligné seulement (pas de « .. » ni de « / »). */
    private static String segment(String s) {
        if (s == null || !s.matches("[A-Za-z0-9_\\-]{1,40}")) {
            throw new ErreurDonnees("Nom de collection ou de document invalide : " + s);
        }
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private HttpResponse<String> envoyer(HttpRequest requete) {
        try {
            return client.send(requete, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            LOG.log(Level.WARNING, "BaseX injoignable : {0}", e.getMessage());
            throw new ErreurDonnees("Base de données injoignable.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ErreurDonnees("Requête interrompue.", e);
        }
    }

    /** Corps de requête REST BaseX : {@code <query><text>…</text><variable name value/></query>}. */
    private static String corpsRequete(String xquery, Map<String, String> variables) {
        try {
            Document d = fabrique().newDocumentBuilder().newDocument();
            Element q = d.createElementNS(REST_NS, "query");
            d.appendChild(q);
            Element t = d.createElementNS(REST_NS, "text");
            t.setTextContent(xquery);
            q.appendChild(t);
            for (Map.Entry<String, String> v : variables.entrySet()) {
                Element e = d.createElementNS(REST_NS, "variable");
                e.setAttribute("name", v.getKey());
                e.setAttribute("value", v.getValue());
                q.appendChild(e);
            }
            return serialiser(d);
        } catch (Exception e) {
            throw new ErreurDonnees("Requête impossible à construire : " + e.getMessage(), e);
        }
    }

    /** Résultat BaseX (suite d'éléments sérialisés bout à bout) -> un texte XML par élément. */
    private static List<String> elements(String resultat) {
        List<String> out = new ArrayList<>();
        if (resultat.isBlank()) {
            return out;
        }
        try {
            String sansDeclaration = resultat.replaceAll("<\\?xml[^>]*\\?>", "");
            Document d = fabrique().newDocumentBuilder()
                    .parse(new InputSource(new StringReader("<resultats>" + sansDeclaration + "</resultats>")));
            for (Node n = d.getDocumentElement().getFirstChild(); n != null; n = n.getNextSibling()) {
                if (n.getNodeType() == Node.ELEMENT_NODE) {
                    out.add(serialiser(n));
                }
            }
            return out;
        } catch (Exception e) {
            throw new ErreurDonnees("Résultat BaseX illisible : " + e.getMessage(), e);
        }
    }

    private static DocumentBuilderFactory fabrique() throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        return f;
    }

    private static String serialiser(Node n) throws Exception {
        var t = TransformerFactory.newInstance().newTransformer();
        t.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
        StringWriter w = new StringWriter();
        t.transform(new DOMSource(n), new StreamResult(w));
        return w.toString();
    }
}
