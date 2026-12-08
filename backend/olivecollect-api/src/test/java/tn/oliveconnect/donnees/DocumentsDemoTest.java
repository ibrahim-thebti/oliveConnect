package tn.oliveconnect.donnees;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import tn.oliveconnect.xml.RapportValidation;
import tn.oliveconnect.xml.ValidateurXSD;

/** Tous les documents de xml/documents (données chargées par initialiser.bxs, exemples d'API) sont valides. */
class DocumentsDemoTest {

    @Test
    void documentsValides() throws Exception {
        ValidateurXSD v = new ValidateurXSD();
        List<String> erreurs = new ArrayList<>();
        List<Path> fichiers;
        try (var flux = Files.walk(EntrepotMemoire.dossierDocuments())) {
            fichiers = flux.filter(f -> f.toString().endsWith(".xml")).toList();
        }
        for (Path f : fichiers) {
            RapportValidation r = v.valider(Files.readString(f, StandardCharsets.UTF_8), null);
            if (!r.valide()) {
                erreurs.add(f.getFileName() + " : " + r.texte());
            }
        }
        assertTrue(fichiers.size() > 20, "documents de démonstration présents");
        assertTrue(erreurs.isEmpty(), String.join("\n", erreurs));
    }
}
