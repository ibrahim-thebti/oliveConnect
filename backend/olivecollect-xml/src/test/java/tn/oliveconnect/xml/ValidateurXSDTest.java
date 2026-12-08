package tn.oliveconnect.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ValidateurXSDTest {

    private static final ValidateurXSD VALIDATEUR = new ValidateurXSD();

    /** Tous les documents de xml/documents (données de départ, exemples d'API). */
    static Stream<Path> documentsDuDepot() throws IOException {
        Path racine = Path.of(System.getProperty("documents.xml", "../../xml/documents"));
        List<Path> fichiers;
        try (Stream<Path> s = Files.walk(racine)) {
            fichiers = s.filter(p -> p.toString().endsWith(".xml")).sorted().toList();
        }
        assertFalse(fichiers.isEmpty(), "aucun document dans " + racine.toAbsolutePath());
        return fichiers.stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("documentsDuDepot")
    void chaqueDocumentDuDepotEstValide(Path fichier) throws IOException {
        RapportValidation r = VALIDATEUR.valider(Files.readString(fichier, StandardCharsets.UTF_8), null);
        assertTrue(r.valide(), fichier + " : " + r.texte());
    }

    @Test
    void champObligatoireManquant() {
        RapportValidation r = VALIDATEUR.valider("""
                <demandeConnexion xmlns="http://oliveconnect.tn/comptes">
                    <identifiant>agri01</identifiant>
                </demandeConnexion>""", "demandeConnexion");
        assertFalse(r.valide());
        assertEquals(1, r.erreurs().size());
        assertTrue(r.erreurs().get(0).startsWith("Ligne "), r.texte());
    }

    @Test
    void champVideRefuse() {
        RapportValidation r = VALIDATEUR.valider("""
                <demandeConnexion xmlns="http://oliveconnect.tn/comptes">
                    <identifiant>   </identifiant><motDePasse>x</motDePasse>
                </demandeConnexion>""", "demandeConnexion");
        assertFalse(r.valide());
        assertTrue(r.erreurs().stream().allMatch(e -> e.startsWith("Ligne 2,")), r.texte());
    }

    @Test
    void mauvaiseRacine() {
        RapportValidation r = VALIDATEUR.valider(
                "<erreur xmlns=\"http://oliveconnect.tn/commun\"><message>x</message></erreur>", "demandeConnexion");
        assertFalse(r.valide());
        assertTrue(r.texte().contains("demandeConnexion"));
    }

    @Test
    void documentMalForme() {
        assertFalse(VALIDATEUR.valider("<demandeConnexion>", null).valide());
    }

    @Test
    void doctypeRefuse() {
        String xxe = "<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>"
                + "<erreur xmlns=\"http://oliveconnect.tn/commun\"><message>&e;</message></erreur>";
        assertFalse(VALIDATEUR.valider(xxe, null).valide());
    }
}
