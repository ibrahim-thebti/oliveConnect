package tn.oliveconnect.donnees;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Interface IEntrepotXML (3.2), fournie par le composant « Accès aux données XML » :
 * les composants métier ne connaissent pas BaseX.
 * <p>
 * [D] Écarts de signature par rapport au modèle : l'identifiant du document est passé à part
 * (DocumentXML.id dans le modèle) et interroger() reçoit des variables externes, pour ne jamais
 * construire une requête XQuery par concaténation de saisies (injection).
 * [D] lister() et supprimer() complètent l'interface : lecture d'une collection entière et retrait d'un
 * document (UC04 A2 : supprimer un verger).
 */
public interface EntrepotXML {

    /** Enregistre (ou remplace) le document {@code collection/identifiant.xml}, après validation XSD. */
    void enregistrer(String collection, String identifiant, String document);

    /** Lit le document {@code collection/identifiant.xml}. */
    Optional<String> lire(String collection, String identifiant);

    /** Tous les documents d'une collection (élément racine sérialisé). */
    List<String> lister(String collection);

    /** Retire le document {@code collection/identifiant.xml} (sans effet s'il n'existe pas). */
    void supprimer(String collection, String identifiant);

    /**
     * Exécute une requête XQuery dont le résultat est une suite d'éléments ; chaque élément est renvoyé
     * sérialisé. Les variables sont déclarées {@code declare variable $nom external;} dans la requête.
     */
    List<String> interroger(String requeteXQuery, Map<String, String> variables);

    /** Vrai si la base répond (contrôle de santé). */
    boolean disponible();
}
