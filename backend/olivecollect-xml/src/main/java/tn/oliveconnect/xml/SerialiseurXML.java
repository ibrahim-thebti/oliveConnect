package tn.oliveconnect.xml;

import java.io.StringReader;
import java.io.StringWriter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.sax.SAXSource;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBElement;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.JAXBIntrospector;
import jakarta.xml.bind.Marshaller;

import org.xml.sax.InputSource;

/**
 * Classe de contrôle SerialiseurXML (étape 2.3, paquetage « Échanges XML »).
 * Sérialisation générique (Object) des objets métier en XML et désérialisation (Partie 3 §2.4) :
 * le composant ne dépend d'aucun paquetage métier (décision de l'étape 2.4).
 * <p>
 * Les classes métier sont générées par JAXB (xjc) à partir des schémas de xml/schemas : un contexte JAXB est
 * créé par paquetage Java, c'est-à-dire par espace de noms XML.
 */
public final class SerialiseurXML {

    private final Map<String, JAXBContext> contextes = new ConcurrentHashMap<>();

    /** Sérialise un objet JAXB (élément racine ou JAXBElement) en texte XML UTF-8 indenté. */
    public String serialiser(Object donnees) {
        try {
            Marshaller m = contexte(typeDeclare(donnees)).createMarshaller();
            m.setProperty(Marshaller.JAXB_ENCODING, "UTF-8");
            m.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, Boolean.TRUE);
            StringWriter sortie = new StringWriter();
            m.marshal(donnees, sortie);
            return sortie.toString();
        } catch (JAXBException e) {
            throw new ErreurXML("Sérialisation impossible : " + e.getMessage(), e);
        }
    }

    /**
     * Désérialise un document dont les classes sont dans le paquetage de {@code type} ;
     * renvoie la valeur de l'élément racine (une sous-classe de {@code type} est acceptée).
     */
    public <T> T deserialiser(String contenu, Class<T> type) {
        try {
            SAXParserFactory fabrique = SAXParserFactory.newInstance();
            fabrique.setNamespaceAware(true);
            fabrique.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            SAXSource source = new SAXSource(fabrique.newSAXParser().getXMLReader(),
                    new InputSource(new StringReader(contenu)));
            Object racine = contexte(type).createUnmarshaller().unmarshal(source);
            return type.cast(JAXBIntrospector.getValue(racine));
        } catch (JAXBException | ClassCastException e) {
            throw new ErreurXML("Désérialisation impossible : " + e.getMessage(), e);
        } catch (Exception e) {
            throw new ErreurXML("Document XML illisible : " + e.getMessage(), e);
        }
    }

    private static Class<?> typeDeclare(Object donnees) {
        return donnees instanceof JAXBElement<?> e ? e.getDeclaredType() : donnees.getClass();
    }

    private JAXBContext contexte(Class<?> type) {
        return contextes.computeIfAbsent(type.getPackageName(), paquetage -> {
            try {
                return JAXBContext.newInstance(paquetage, type.getClassLoader());
            } catch (JAXBException e) {
                throw new ErreurXML("Contexte JAXB impossible pour " + paquetage + " : " + e.getMessage(), e);
            }
        });
    }
}
