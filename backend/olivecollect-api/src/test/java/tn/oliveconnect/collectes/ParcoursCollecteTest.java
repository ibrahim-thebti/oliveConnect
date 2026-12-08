package tn.oliveconnect.collectes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import tn.oliveconnect.alertes.PasserelleNotification;
import tn.oliveconnect.comptes.GestionnaireComptes;
import tn.oliveconnect.donnees.Depots;
import tn.oliveconnect.donnees.EntrepotMemoire;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.metier.Horloge;
import tn.oliveconnect.parametres.GestionnaireParametres;
import tn.oliveconnect.pressoirs.GestionnairePressoirs;
import tn.oliveconnect.ressources.GestionnaireRessources;
import tn.oliveconnect.suivi.GestionnaireSuivi;
import tn.oliveconnect.suivi.TableauBord;
import tn.oliveconnect.vergers.GestionnaireVergers;

/**
 * Parcours de bout en bout sur les données de démonstration :
 * UC27 déclarer -> UC10 valider -> UC11 planifier -> UC16 affecter -> UC14 avancement -> UC13 tableau de bord ;
 * avec les erreurs des maquettes (RG05.1, RG11.4, RG14.1, UC06 après démarrage).
 */
class ParcoursCollecteTest {

    private Depots depots;
    private PasserelleNotification passerelle;
    private GestionnaireRecoltes recoltes;
    private GestionnaireRessources ressources;
    private GestionnaireTournees tournees;
    private GestionnaireSuivi suivi;
    private ServiceCarte carte;

    @BeforeEach
    void preparer() {
        depots = new Depots(EntrepotMemoire.demonstration());
        passerelle = new PasserelleNotification(depots);
        GestionnaireParametres parametres = new GestionnaireParametres(depots);
        GestionnaireVergers vergers = new GestionnaireVergers(depots, parametres);
        recoltes = new GestionnaireRecoltes(depots, vergers, passerelle);
        ressources = new GestionnaireRessources(depots, passerelle);
        GestionnairePressoirs pressoirs = new GestionnairePressoirs(depots, parametres, null, null, passerelle);
        tournees = new GestionnaireTournees(depots, new GestionnaireComptes(depots), pressoirs, ressources, passerelle);
        suivi = new GestionnaireSuivi(depots);
        carte = new ServiceCarte();
        carte.depots = depots;
        carte.parametres = parametres;
        carte.recoltes = recoltes;
    }

    private Recolte declarer(String verger, String agri, int kg, LocalDate date) {
        DeclarationRecolte d = new DeclarationRecolte();
        d.setIdVerger(verger);
        d.setType(TypeDeclaration.PLANIFIEE);
        d.setDateSouhaitee(date);
        d.setQuantiteEstimee(BigDecimal.valueOf(kg));
        return recoltes.declarerRecolte(d, agri);
    }

    private PlanificationTournee planification(LocalDate date, String pressoir, String... demandes) {
        PlanificationTournee p = new PlanificationTournee();
        p.setDate(date);
        p.setIdChef("u-chef");
        p.setIdPressoir(pressoir);
        p.getIdDemande().addAll(java.util.List.of(demandes));
        return p;
    }

    @Test
    void parcoursComplet() {
        LocalDate demain = Horloge.aujourdhui().plusDays(1);
        Recolte r = declarer("v-zitouna", "u-agri01", 2500, demain);
        assertEquals(StatutDemande.EN_ATTENTE_VALIDATION, r.getStatutDemande());

        // RG05.1 : une seule récolte active par verger
        ErreurMetier doublon = assertThrows(ErreurMetier.class, () -> declarer("v-zitouna", "u-agri01", 100, demain));
        assertEquals("Une récolte est déjà en cours pour ce verger", doublon.getMessage());

        assertEquals(1, recoltes.demandesAValider(false).size());
        recoltes.valider(r.getId(), "Sonia Karray");
        assertTrue(passerelle.mesNotifications("u-agri01").size() >= 1, "agriculteur notifié de la validation");

        // UC11 : la demande validée est proposée, le bilan contrôle capacité et ressources
        PreparationPlanification prep = tournees.preparerPlanification(demain);
        assertEquals(1, prep.getRecolte().size());
        assertFalse(prep.getChef().isEmpty());
        BilanTournee bilan = tournees.evaluer(planification(demain, "p-sfax", r.getId()));
        assertTrue(bilan.isCapaciteSuffisante());
        assertTrue(bilan.isRessourcesSuffisantes());

        Tournee t = tournees.planifierTournee(planification(demain, "p-sfax", r.getId()));
        assertEquals(StatutTournee.PLANIFIEE, t.getStatut());
        assertEquals(0, new BigDecimal("2500").compareTo(t.getQuantiteEstimee()));
        assertFalse(passerelle.mesNotifications("u-logistique").isEmpty(), "logistique notifiée");

        // UC14 : pas de démarrage sans ressources validées
        assertThrows(ErreurMetier.class, () -> tournees.demarrer(t.getId(), "u-chef"));

        // UC16 : affectations ; une benne de 3000 kg couvre 2500 kg
        ressources.affecter(t.getId(), "OUV-01");
        ressources.affecter(t.getId(), "TR-01");
        ressources.affecter(t.getId(), "BN-01");
        assertEquals("Affectations enregistrées, chef d'équipe notifié", ressources.validerAffectations(t.getId()));

        // UC14
        tournees.demarrer(t.getId(), "u-chef");
        ErreurMetier tardive = assertThrows(ErreurMetier.class, () -> {
            ModificationCollecte m = new ModificationCollecte();
            m.setQuantiteEstimee(BigDecimal.TEN);
            recoltes.modifierCollecte(r.getId(), m, "u-agri01");
        });
        assertEquals("Tournée démarrée : modification impossible", tardive.getMessage());

        SaisieAvancement trop = new SaisieAvancement();
        trop.setIdRecolte(r.getId());
        trop.setIdBenne("BN-01");
        trop.setQuantiteRecoltee(new BigDecimal("3500"));
        trop.setStatutVerger(StatutRecolte.EN_COURS);
        ErreurMetier invalide = assertThrows(ErreurMetier.class,
                () -> tournees.saisirAvancement(t.getId(), trop, "u-chef"));
        assertEquals("Quantité invalide", invalide.getMessage());

        SaisieAvancement s = new SaisieAvancement();
        s.setIdRecolte(r.getId());
        s.setIdBenne("BN-01");
        s.setQuantiteRecoltee(new BigDecimal("2400"));
        s.setStatutVerger(StatutRecolte.TERMINEE);
        assertEquals(100, tournees.saisirAvancement(t.getId(), s, "u-chef").getAvancement());
        assertEquals(StatutTournee.TERMINEE, tournees.terminer(t.getId(), "u-chef").getStatut());

        // UC13 : quantités récoltées ; rendement nul tant que rien n'est réceptionné
        TableauBord tb = suivi.tableauBord(null, null, null, null);
        assertEquals(0, new BigDecimal("2400").compareTo(tb.getQuantiteRecoltee()));
        assertEquals(1, tb.getParTournee().size());
        assertNotNull(tb.getParVerger().get(0).getNomVerger());

        // UC02 : quantité collectée publique
        assertEquals(0, new BigDecimal("2400").compareTo(carte.accueil().getQuantiteCollectee()));
    }

    @Test
    void capaciteDuPressoirInsuffisante() {
        LocalDate demain = Horloge.aujourdhui().plusDays(1);
        Recolte a = declarer("v-sidimansour", "u-agri02", 9000, demain);
        recoltes.valider(a.getId(), "RCO");
        // Huilerie d'Agareb : 8 000 kg/jour -> E1 avec alternative (Huilerie de Sfax)
        ErreurMetier e = assertThrows(ErreurMetier.class,
                () -> tournees.planifierTournee(planification(demain, "p-agareb", a.getId())));
        assertEquals("Capacité du pressoir insuffisante", e.getMessage());
        assertTrue(e.details().stream().anyMatch(d -> d.contains("Huilerie de Sfax")), e.details().toString());
    }

    @Test
    void carteFiltreeEtVueEtendue() {
        CarteVergers tous = carte.carte(new ServiceCarte.Filtres(null, null, null), null, null);
        assertEquals(4, tous.getVergerCarte().size());
        CarteVergers murs = carte.carte(new ServiceCarte.Filtres(70, null, null), "u-agri01", null);
        assertEquals(2, murs.getVergerCarte().size());
        assertTrue(murs.getVergerCarte().stream().anyMatch(CarteVergers.VergerCarte::isMien));
        CarteVergers chetoui = carte.carte(new ServiceCarte.Filtres(null, "CHETOUI", null),
                "u-collecte", tn.oliveconnect.comptes.Profil.RESPONSABLE_COLLECTE);
        assertEquals(2, chetoui.getVergerCarte().size());
        assertNotNull(chetoui.getVergerCarte().get(0).getDemandesEnCours());
    }
}
