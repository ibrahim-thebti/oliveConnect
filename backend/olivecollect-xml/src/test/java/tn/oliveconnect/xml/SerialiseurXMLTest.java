package tn.oliveconnect.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import tn.oliveconnect.xml.essai.Essai;

class SerialiseurXMLTest {

    private final SerialiseurXML serialiseur = new SerialiseurXML();

    @Test
    void allerRetour() {
        Essai e = new Essai();
        e.nom = "Chemlali & Chétoui";
        e.quantite = 42;
        String xml = serialiseur.serialiser(e);
        assertTrue(xml.contains("Chemlali &amp; Chétoui"), xml);
        Essai relu = serialiseur.deserialiser(xml, Essai.class);
        assertEquals(e.nom, relu.nom);
        assertEquals(42, relu.quantite);
    }

    @Test
    void documentIllisible() {
        assertThrows(ErreurXML.class, () -> serialiseur.deserialiser("<pas-fini", Essai.class));
    }
}
