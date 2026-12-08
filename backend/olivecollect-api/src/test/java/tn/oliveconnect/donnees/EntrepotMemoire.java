package tn.oliveconnect.donnees;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import tn.oliveconnect.xml.RapportValidation;
import tn.oliveconnect.xml.ValidateurXSD;

/**
 * Entrepôt XML en mémoire pour les tests : mêmes règles que EntrepotBaseX (validation XSD de chaque document
 * enregistré), chargé avec les documents de démonstration de xml/documents (mêmes collections que
 * database/initialiser.bxs).
 */
public class EntrepotMemoire implements EntrepotXML {

    /** Dossier de xml/documents -> collection BaseX (database/initialiser.bxs). */
    private static final Map<String, String> COLLECTIONS = Map.of(
            "comptes", "utilisateurs", "parametres", "parametres", "campagnes", "campagnes",
            "vergers", "vergers", "pressoirs", "pressoirs", "ressources", "ressources");

    private static final ValidateurXSD VALIDATEUR = new ValidateurXSD();

    private final Map<String, Map<String, String>> collections = new TreeMap<>();

    public static Path dossierDocuments() {
        return Path.of(System.getProperty("documents.xml", "../../xml/documents"));
    }

    /** Entrepôt chargé avec les données de démonstration. */
    public static EntrepotMemoire demonstration() {
        EntrepotMemoire e = new EntrepotMemoire();
        COLLECTIONS.forEach((dossier, collection) -> {
            try (var fichiers = Files.list(dossierDocuments().resolve(dossier))) {
                for (Path f : fichiers.filter(x -> x.toString().endsWith(".xml")).toList()) {
                    String nom = f.getFileName().toString();
                    e.collections.computeIfAbsent(collection, k -> new TreeMap<>())
                            .put(nom.substring(0, nom.length() - 4), Files.readString(f, StandardCharsets.UTF_8));
                }
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        });
        return e;
    }

    @Override
    public void enregistrer(String collection, String identifiant, String document) {
        RapportValidation r = VALIDATEUR.valider(document, null);
        if (!r.valide()) {
            throw new ErreurDonnees("Document refusé par les schémas XSD : " + r.texte());
        }
        collections.computeIfAbsent(collection, k -> new TreeMap<>()).put(identifiant, document);
    }

    @Override
    public Optional<String> lire(String collection, String identifiant) {
        return Optional.ofNullable(collections.getOrDefault(collection, Map.of()).get(identifiant));
    }

    @Override
    public List<String> lister(String collection) {
        return new ArrayList<>(collections.getOrDefault(collection, Map.of()).values());
    }

    @Override
    public void supprimer(String collection, String identifiant) {
        collections.getOrDefault(collection, new TreeMap<>()).remove(identifiant);
    }

    @Override
    public List<String> interroger(String requeteXQuery, Map<String, String> variables) {
        throw new UnsupportedOperationException("XQuery non disponible en mémoire");
    }

    @Override
    public boolean disponible() {
        return true;
    }

    public int taille(String collection) {
        return collections.getOrDefault(collection, Map.of()).size();
    }
}
