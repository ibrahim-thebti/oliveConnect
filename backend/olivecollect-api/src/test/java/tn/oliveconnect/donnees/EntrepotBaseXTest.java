package tn.oliveconnect.donnees;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** BaseX 13 répond 200 avec un listing vide pour un document absent : il doit être lu comme « absent ». */
class EntrepotBaseXTest {

    @Test
    void listingVideEstUnDocumentAbsent() {
        assertTrue(EntrepotBaseX.estListingBaseX("<database xmlns=\"http://basex.org/rest\" name=\"olivecollect\"/>"));
        assertTrue(EntrepotBaseX.estListingBaseX(
                "<?xml version=\"1.0\"?>\n<rest:database xmlns:rest=\"http://basex.org/rest\" name=\"olivecollect\"/>"));
    }

    @Test
    void documentMetierNEstPasUnListing() {
        assertFalse(EntrepotBaseX.estListingBaseX(
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<tracteur xmlns=\"http://oliveconnect.tn/ressources\">"
                        + "<code>TR-01</code></tracteur>"));
    }
}
