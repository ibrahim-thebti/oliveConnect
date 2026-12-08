package tn.oliveconnect.alertes;

import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.donnees.Depots;
import tn.oliveconnect.donnees.Identifiants;
import tn.oliveconnect.echanges.GestionnaireEchangesXML;
import tn.oliveconnect.echanges.InterfaceServiceMeteo;
import tn.oliveconnect.echanges.Sens;
import tn.oliveconnect.echanges.SourceIndisponible;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.metier.Horloge;
import tn.oliveconnect.vergers.DonneesMeteo;
import tn.oliveconnect.vergers.GestionnaireVergers;
import tn.oliveconnect.vergers.Verger;
import tn.oliveconnect.xml.RapportValidation;
import tn.oliveconnect.xml.SerialiseurXML;
import tn.oliveconnect.xml.ValidateurXSD;

/**
 * Contrôle GestionnaireAlertes (2.3), composant « Alertes » (3.2) : UC07 « Signaler une alerte verger » (E09),
 * UC12 « Traiter une alerte verger » (E14) et suivi des alertes de l'agriculteur (UC08, E10).
 */
@ApplicationScoped
public class GestionnaireAlertes {

    private static final Logger LOG = Logger.getLogger(GestionnaireAlertes.class.getName());

    static final String DESCRIPTION_OBLIGATOIRE = "Description obligatoire pour le type « Autre »";
    static final String MOTIF_OBLIGATOIRE = "Motif obligatoire";
    static final String DECISION_OBLIGATOIRE = "Décision obligatoire";

    @Inject
    Depots depots;
    @Inject
    GestionnaireVergers vergers;
    @Inject
    InterfaceServiceMeteo meteo;
    @Inject
    GestionnaireEchangesXML echanges;
    @Inject
    PasserelleNotification passerelle;

    private final ValidateurXSD validateur = new ValidateurXSD();
    private final SerialiseurXML serialiseur = new SerialiseurXML();

    /**
     * signalerAlerte(idVerger, type, description, position) — séquence UC07 :
     * AlerteVerger.creer(statut NOUVELLE), InterfaceServiceMeteo.obtenirDonnees(position), associerContexte,
     * SerialiseurXML.serialiser + ValidateurXSD.valider (UC26), Notification.creer, diffuser au Responsable de collecte.
     */
    public AlerteVerger signalerAlerte(SignalementAlerte s, String idAgriculteur) {
        Verger v = vergers.sonVerger(s.getIdVerger(), idAgriculteur);
        if (s.getType() == TypeAlerte.AUTRE && !Horloge.renseigne(s.getDescription())) {
            throw ErreurMetier.invalide(DESCRIPTION_OBLIGATOIRE);
        }
        AlerteVerger a = new AlerteVerger();
        a.setId(Identifiants.nouveau("a"));
        a.setIdVerger(v.getId());
        a.setNomVerger(v.getNom());
        a.setIdAgriculteur(idAgriculteur);
        a.setDateHeure(Horloge.maintenant());
        a.setType(s.getType());
        a.setDescription(Horloge.renseigne(s.getDescription()) ? s.getDescription().trim() : null);
        a.setLatitude(s.getLatitude());
        a.setLongitude(s.getLongitude());
        a.setStatut(StatutAlerte.NOUVELLE);
        a.getEvenement().add(Horloge.evenement("Alerte signalée (Nouvelle)"));
        associerContexte(a, v);
        // Document XML de l'alerte, validé par XSD (RG07.4, inclusion de UC26)
        GestionnaireEchangesXML.Produit doc = echanges.produire(new ObjectFactory().createAlerte(a), "alerte", Sens.PRODUIT);
        if (!doc.valide()) {
            throw ErreurMetier.invalide("Document XML de l'alerte invalide : " + String.join(" ; ", doc.document().getErreur()));
        }
        depots.alertes().enregistrer(a);
        passerelle.diffuserAuProfil(Profil.RESPONSABLE_COLLECTE, "Nouvelle alerte : " + libelle(a.getType()),
                "Verger « " + v.getNom() + " »" + (a.getDescription() == null ? "" : " : " + a.getDescription()),
                "/collecte/alertes");
        return a;
    }

    /**
     * associerContexte(releve, mesure) : dernières données du service météo / capteurs pour la position.
     * [D] Si le service ne répond pas, l'alerte est enregistrée sans contexte (le signalement n'est pas perdu).
     */
    private void associerContexte(AlerteVerger a, Verger v) {
        try {
            String xml = meteo.obtenirDonnees(a.getLatitude(), a.getLongitude(), v.getId());
            RapportValidation r = validateur.valider(xml, "donneesMeteo");
            echanges.journaliser("donneesMeteo", GestionnaireEchangesXML.SOURCE_METEO, Sens.IMPORT, xml, r);
            if (r.valide()) {
                DonneesMeteo m = serialiseur.deserialiser(xml, DonneesMeteo.class);
                a.setContexteMeteo(m.getReleveMeteo());
                a.setContexteMaturite(m.getMesureMaturite());
                vergers.enregistrerDonnees(v.getId(), m.getReleveMeteo(), m.getMesureMaturite());
            }
        } catch (SourceIndisponible e) {
            LOG.warning("Alerte " + a.getId() + " enregistrée sans contexte météo : " + e.getMessage());
        }
    }

    /** UC08 : alertes de l'agriculteur (RG08.1 ses propres données). */
    public List<AlerteVerger> mesAlertes(String idAgriculteur) {
        return depots.alertes().filtrer(a -> a.getIdAgriculteur().equals(idAgriculteur)).stream()
                .sorted(Comparator.comparing(AlerteVerger::getDateHeure).reversed()).toList();
    }

    /** UC12 étape 2 : alertes à traiter (nouvelles et prises en charge d'abord), ou toutes. */
    public List<AlerteVerger> alertes(boolean aTraiterSeulement) {
        return depots.alertes().tous().stream()
                .filter(a -> !aTraiterSeulement || a.getStatut() == StatutAlerte.NOUVELLE
                        || a.getStatut() == StatutAlerte.PRISE_EN_CHARGE)
                .sorted(Comparator.comparing((AlerteVerger a) -> a.getStatut().ordinal())
                        .thenComparing(AlerteVerger::getDateHeure, Comparator.reverseOrder()))
                .toList();
    }

    public AlerteVerger alerte(String id) {
        return depots.alertes().exiger(id, "Alerte introuvable");
    }

    /** UC12 étapes 3-4 : prise en charge (Nouvelle -> Prise en charge, RG12.1). */
    public AlerteVerger prendreEnCharge(String id, String responsable) {
        AlerteVerger a = alerte(id);
        if (a.getStatut() != StatutAlerte.NOUVELLE) {
            throw ErreurMetier.conflit("Alerte déjà prise en charge");
        }
        a.setStatut(StatutAlerte.PRISE_EN_CHARGE);
        a.getEvenement().add(Horloge.evenement("Prise en charge par " + responsable));
        return depots.alertes().enregistrer(a);
    }

    /** UC12 étapes 5-6 : décision saisie, alerte « Traitée », agriculteur notifié. */
    public AlerteVerger traiter(String id, String decision, String responsable) {
        if (!Horloge.renseigne(decision)) {
            throw ErreurMetier.invalide(DECISION_OBLIGATOIRE);
        }
        AlerteVerger a = enCours(id);
        a.setStatut(StatutAlerte.TRAITEE);
        a.setDecision(decision.trim());
        a.getEvenement().add(Horloge.evenement("Traitée par " + responsable + " : " + decision.trim()));
        depots.alertes().enregistrer(a);
        passerelle.diffuser(a.getIdAgriculteur(), "Alerte traitée",
                "Votre alerte (" + libelle(a.getType()) + ", verger « " + a.getNomVerger() + " ») a été traitée : "
                        + a.getDecision(), "/agriculteur/suivi");
        return a;
    }

    /** UC12 A2 : alerte non fondée, rejetée avec un motif (RG12.2), agriculteur notifié. */
    public AlerteVerger rejeter(String id, String motif, String responsable) {
        if (!Horloge.renseigne(motif)) {
            throw ErreurMetier.invalide(MOTIF_OBLIGATOIRE);
        }
        AlerteVerger a = enCours(id);
        a.setStatut(StatutAlerte.REJETEE);
        a.setMotifRejet(motif.trim());
        a.getEvenement().add(Horloge.evenement("Rejetée par " + responsable + " : " + motif.trim()));
        depots.alertes().enregistrer(a);
        passerelle.diffuser(a.getIdAgriculteur(), "Alerte rejetée",
                "Votre alerte (" + libelle(a.getType()) + ", verger « " + a.getNomVerger() + " ») a été rejetée : "
                        + a.getMotifRejet(), "/agriculteur/suivi");
        return a;
    }

    private AlerteVerger enCours(String id) {
        AlerteVerger a = alerte(id);
        if (a.getStatut() == StatutAlerte.TRAITEE || a.getStatut() == StatutAlerte.REJETEE) {
            throw ErreurMetier.conflit("Alerte déjà traitée");
        }
        return a;
    }

    static String libelle(TypeAlerte t) {
        return switch (t) {
            case MATURITE_OPTIMALE -> "maturité optimale";
            case PLUIE -> "pluie";
            case RAVAGEURS -> "ravageurs";
            case AUTRE -> "autre";
        };
    }
}
