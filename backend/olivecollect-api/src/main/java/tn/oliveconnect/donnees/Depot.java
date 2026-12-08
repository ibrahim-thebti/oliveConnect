package tn.oliveconnect.donnees;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.metier.ErreurMetier.Nature;
import tn.oliveconnect.xml.SerialiseurXML;

/**
 * Collection d'entités d'une classe d'analyse (2.3), persistée par IEntrepotXML : un document XML par objet.
 * <p>
 * [D] Les classes d'entité sont générées depuis les XSD (xjc) ; leurs opérations de classe (static en UML :
 * rechercher, lister, existe…) sont réalisées par les gestionnaires à l'aide de ce dépôt. Les volumes de la
 * coopérative (quelques centaines de comptes et de vergers, ENF4) permettent de filtrer en mémoire.
 *
 * @param <T> classe JAXB de l'entité
 */
public final class Depot<T> {

    private static final SerialiseurXML SERIALISEUR = new SerialiseurXML();

    private final EntrepotXML entrepot;
    private final String collection;
    private final Class<T> type;
    private final Function<T, String> identifiant;
    private final Function<T, Object> racine;

    /**
     * @param racine construit l'élément racine du document (ObjectFactory.createXxx) ; l'identité si la classe
     *               est déjà un élément racine (@XmlRootElement)
     */
    public Depot(EntrepotXML entrepot, String collection, Class<T> type,
                 Function<T, String> identifiant, Function<T, Object> racine) {
        this.entrepot = entrepot;
        this.collection = collection;
        this.type = type;
        this.identifiant = identifiant;
        this.racine = racine;
    }

    public String collection() {
        return collection;
    }

    public List<T> tous() {
        return entrepot.lister(collection).stream().map(this::lireXml).toList();
    }

    public List<T> filtrer(Predicate<? super T> condition) {
        return tous().stream().filter(condition).toList();
    }

    public <C extends Comparable<? super C>> List<T> filtrer(Predicate<? super T> condition,
                                                               Function<? super T, C> tri) {
        return tous().stream().filter(condition).sorted(Comparator.comparing(tri)).toList();
    }

    public boolean existe(Predicate<? super T> condition) {
        return tous().stream().anyMatch(condition);
    }

    public Optional<T> lire(String id) {
        return entrepot.lire(collection, id).map(this::lireXml);
    }

    /** Lecture d'un objet qui doit exister : sinon ErreurMetier INTROUVABLE avec ce message. */
    public T exiger(String id, String messageIntrouvable) {
        return lire(id).orElseThrow(() -> new ErreurMetier(Nature.INTROUVABLE, messageIntrouvable));
    }

    /** Enregistre l'objet (document validé par XSD avant d'être stocké). */
    public T enregistrer(T objet) {
        entrepot.enregistrer(collection, identifiant.apply(objet), xml(objet));
        return objet;
    }

    public void supprimer(String id) {
        entrepot.supprimer(collection, id);
    }

    /** Document XML de l'objet (élément racine). */
    public String xml(T objet) {
        return SERIALISEUR.serialiser(racine.apply(objet));
    }

    private T lireXml(String xml) {
        return SERIALISEUR.deserialiser(xml, type);
    }
}
