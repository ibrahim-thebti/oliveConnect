package tn.oliveconnect.xml;

import java.io.IOException;
import java.io.StringReader;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.sax.SAXSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;

import org.w3c.dom.Document;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.XMLReader;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/**
 * Classe de contrôle ValidateurXSD (étape 2.3, paquetage « Échanges XML »).
 * Valide un document XML par rapport aux schémas XSD d'OliveConnect et produit un rapport d'erreurs
 * (ligne et message, UC26 ; Partie 3 §2.3).
 * <p>
 * Tous les schémas sont chargés une seule fois à partir du catalogue {@code /schemas/oliveconnect.xsd}.
 */
public final class ValidateurXSD {

    private static final String CATALOGUE = "/schemas/oliveconnect.xsd";

    private final Schema schema;

    public ValidateurXSD() {
        URL catalogue = ValidateurXSD.class.getResource(CATALOGUE);
        if (catalogue == null) {
            throw new IllegalStateException("Catalogue des schémas introuvable : " + CATALOGUE);
        }
        try {
            SchemaFactory fabrique = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
            // Les schémas sont embarqués dans le jar : aucun accès réseau n'est nécessaire
            fabrique.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            fabrique.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "file,jar,wsjar,vfs,bundleresource");
            this.schema = fabrique.newSchema(catalogue);
        } catch (SAXException e) {
            throw new IllegalStateException("Schémas XSD invalides : " + e.getMessage(), e);
        }
    }

    /**
     * Valide {@code contenu} ; {@code typeDocument} est le nom local attendu de l'élément racine
     * (par exemple « demandeConnexion »), ou {@code null} pour accepter toute racine déclarée.
     */
    public RapportValidation valider(String contenu, String typeDocument) {
        List<String> erreurs = new ArrayList<>();
        Document document;
        try {
            document = analyser(contenu);
        } catch (SAXParseException e) {
            erreurs.add(ligne(e));
            return new RapportValidation(false, erreurs);
        } catch (SAXException | IOException e) {
            erreurs.add(e.getMessage());
            return new RapportValidation(false, erreurs);
        }
        String racine = document.getDocumentElement().getLocalName();
        if (typeDocument != null && !typeDocument.equals(racine)) {
            erreurs.add("Élément racine « " + racine + " » : « " + typeDocument + " » attendu.");
            return new RapportValidation(false, erreurs);
        }
        Validator validateur = schema.newValidator();
        validateur.setErrorHandler(new ErrorHandler() {
            @Override public void warning(SAXParseException e) { }
            @Override public void error(SAXParseException e) { erreurs.add(ligne(e)); }
            @Override public void fatalError(SAXParseException e) { erreurs.add(ligne(e)); }
        });
        try {
            // Le texte est revalidé (et non l'arbre DOM) pour que les erreurs gardent leur ligne et leur colonne
            validateur.validate(new SAXSource(lecteurSur(), new InputSource(new StringReader(contenu))));
        } catch (SAXException | IOException e) {
            if (erreurs.isEmpty()) {
                erreurs.add(e.getMessage());
            }
        }
        return new RapportValidation(erreurs.isEmpty(), erreurs);
    }

    private static Document analyser(String contenu) throws SAXException, IOException {
        try {
            DocumentBuilderFactory fabrique = DocumentBuilderFactory.newInstance();
            fabrique.setNamespaceAware(true);
            // Protection XXE : ni DTD ni entité externe
            fabrique.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            fabrique.setXIncludeAware(false);
            fabrique.setExpandEntityReferences(false);
            var analyseur = fabrique.newDocumentBuilder();
            analyseur.setErrorHandler(null);
            return analyseur.parse(new InputSource(new StringReader(contenu)));
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static XMLReader lecteurSur() throws SAXException {
        try {
            SAXParserFactory fabrique = SAXParserFactory.newInstance();
            fabrique.setNamespaceAware(true);
            // Protection XXE : ni DTD ni entité externe
            fabrique.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            fabrique.setXIncludeAware(false);
            return fabrique.newSAXParser().getXMLReader();
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String ligne(SAXParseException e) {
        if (e.getLineNumber() < 0) {
            return e.getMessage();
        }
        return "Ligne " + e.getLineNumber() + ", colonne " + e.getColumnNumber() + " : " + e.getMessage();
    }
}
