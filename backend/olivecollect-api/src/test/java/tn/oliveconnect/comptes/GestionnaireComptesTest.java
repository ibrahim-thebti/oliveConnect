package tn.oliveconnect.comptes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tn.oliveconnect.donnees.Depots;
import tn.oliveconnect.donnees.EntrepotMemoire;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.metier.ErreurMetier.Nature;

/** UC24 : séquence de l'étape 2.2, sur les comptes de démonstration de xml/documents/comptes. */
class GestionnaireComptesTest {

    private GestionnaireComptes gestionnaire;

    @BeforeEach
    void preparer() {
        gestionnaire = new GestionnaireComptes(new Depots(EntrepotMemoire.demonstration()));
    }

    @Test
    void connexionReussieAgriculteur() {
        Utilisateur u = gestionnaire.authentifier("agri01", "Agri#2026");
        assertEquals(Profil.AGRICULTEUR, u.getProfil());
        assertTrue(u instanceof Agriculteur, "la généralisation Utilisateur <- Agriculteur est conservée");
        assertEquals("Sfax", ((Agriculteur) u).getLocalite());
    }

    @Test
    void mauvaisMotDePasse() {
        ErreurMetier e = assertThrows(ErreurMetier.class, () -> gestionnaire.authentifier("agri01", "faux"));
        assertEquals(Nature.NON_AUTHENTIFIE, e.nature());
        assertEquals("Identifiant ou mot de passe incorrect", e.getMessage());
    }

    @Test
    void identifiantInconnuMemeMessage() {
        ErreurMetier e = assertThrows(ErreurMetier.class, () -> gestionnaire.authentifier("personne", "x"));
        assertEquals("Identifiant ou mot de passe incorrect", e.getMessage());
    }

    @Test
    void compteNonActif() {
        ErreurMetier e = assertThrows(ErreurMetier.class, () -> gestionnaire.authentifier("inactif", "Inactif#2026"));
        assertEquals(Nature.INTERDIT, e.nature());
        assertEquals("Compte non actif", e.getMessage());
    }

    @Test
    void hachage() {
        String h = HachageMotDePasse.hacher("secret");
        assertTrue(HachageMotDePasse.verifier("secret", h));
        assertFalse(HachageMotDePasse.verifier("Secret", h));
        assertFalse(HachageMotDePasse.verifier("secret", "n'importe quoi"));
    }

    @Test
    void inscriptionPuisAcceptation() {
        NouvelleInscription n = new NouvelleInscription();
        n.setNom("Zouari");
        n.setPrenom("Imen");
        n.setTelephone("+21629000001");
        n.setEmail("imen.zouari@exemple.tn");
        n.setLocalite("Mahrès");
        DemandeInscription d = gestionnaire.demanderInscription(n);
        assertEquals(StatutInscription.EN_ATTENTE, d.getStatut());
        ErreurMetier doublon = assertThrows(ErreurMetier.class, () -> gestionnaire.demanderInscription(n));
        assertEquals("Un compte ou une demande existe déjà", doublon.getMessage());

        CompteCree c = gestionnaire.accepterDemande(d.getId());
        assertEquals(Profil.AGRICULTEUR, c.getCompte().getProfil());
        Utilisateur u = gestionnaire.authentifier(c.getCompte().getLogin(), c.getMotDePasseProvisoire());
        assertTrue(u instanceof Agriculteur);
    }

    @Test
    void creationCompteIdentifiantUnique() {
        NouveauCompte n = new NouveauCompte();
        n.setIdentifiant("agri01");
        n.setNom("Doublon");
        n.setProfil(Profil.CHEF_EQUIPE);
        ErreurMetier e = assertThrows(ErreurMetier.class, () -> gestionnaire.creerCompte(n));
        assertEquals("Identifiant déjà utilisé", e.getMessage());
    }

    @Test
    void desactivationEmpecheLaConnexion() {
        gestionnaire.desactiverCompte("u-chef", "u-admin");
        ErreurMetier e = assertThrows(ErreurMetier.class, () -> gestionnaire.authentifier("chef", "x"));
        assertTrue(e.getMessage().equals("Compte non actif") || e.getMessage().startsWith("Identifiant"));
        assertFalse(gestionnaire.compte("u-chef").orElseThrow().isActif());
    }
}
