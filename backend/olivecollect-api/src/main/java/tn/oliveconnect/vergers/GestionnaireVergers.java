package tn.oliveconnect.vergers;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import tn.oliveconnect.collectes.StatutDemande;
import tn.oliveconnect.collectes.StatutRecolte;
import tn.oliveconnect.donnees.Depots;
import tn.oliveconnect.donnees.Identifiants;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.metier.Horloge;
import tn.oliveconnect.parametres.GestionnaireParametres;

/**
 * Composant « Vergers » (3.2), interface IVergers : UC04 « Gérer ses vergers » (E05, E06), recherche des vergers
 * d'un propriétaire (Verger.rechercherParProprietaire, UC05, UC07) et données du service météo / capteurs.
 * [D] Contrôle GestionnaireVergers : UC04 n'est pas un cas prioritaire, ce contrôle n'apparaît pas dans la 2.3.
 */
@ApplicationScoped
public class GestionnaireVergers {

    static final String RECOLTE_EN_COURS = "Suppression impossible : récolte en cours";
    static final String SUPERFICIE_INVALIDE = "Superficie invalide";
    /** [D] Historique gardé dans le document du verger. */
    static final int HISTORIQUE = 10;

    @Inject
    Depots depots;

    @Inject
    GestionnaireParametres parametres;

    public GestionnaireVergers() {
    }

    public GestionnaireVergers(Depots depots, GestionnaireParametres parametres) {
        this.depots = depots;
        this.parametres = parametres;
    }

    /** Verger.rechercherParProprietaire(idAgriculteur) : ses vergers et leur maturité. */
    public List<Verger> rechercherParProprietaire(String idAgriculteur) {
        return depots.vergers().filtrer(v -> idAgriculteur.equals(v.getIdAgriculteur()), Verger::getNom);
    }

    public List<Verger> tous() {
        return depots.vergers().tous().stream().sorted(Comparator.comparing(Verger::getNom)).toList();
    }

    public Optional<Verger> verger(String id) {
        return depots.vergers().lire(id);
    }

    /** Verger de l'agriculteur connecté (RG04.1 : un verger appartient à un seul agriculteur). */
    public Verger sonVerger(String idVerger, String idAgriculteur) {
        Verger v = depots.vergers().exiger(idVerger, "Verger introuvable");
        if (!v.getIdAgriculteur().equals(idAgriculteur)) {
            throw ErreurMetier.interdit();
        }
        return v;
    }

    /** UC04 étapes 5-6 : enregistre un nouveau verger rattaché à l'agriculteur. */
    public Verger creer(Verger saisie, String idAgriculteur) {
        controler(saisie);
        if (depots.utilisateurs().lire(idAgriculteur).isEmpty()) {
            throw ErreurMetier.invalide("Agriculteur introuvable");
        }
        saisie.setId(Identifiants.nouveau("v"));
        saisie.setIdAgriculteur(idAgriculteur);
        saisie.setNiveauMaturite(null);
        saisie.getMesureMaturite().clear();
        saisie.getReleveMeteo().clear();
        return depots.vergers().enregistrer(saisie);
    }

    /** UC04 A1 : modifier un verger (les mesures et relevés déjà reçus sont conservés). */
    public Verger modifier(String idVerger, Verger saisie, String idAgriculteur) {
        Verger actuel = idAgriculteur == null ? depots.vergers().exiger(idVerger, "Verger introuvable")
                : sonVerger(idVerger, idAgriculteur);
        controler(saisie);
        saisie.setId(actuel.getId());
        saisie.setIdAgriculteur(actuel.getIdAgriculteur());
        saisie.setNiveauMaturite(actuel.getNiveauMaturite());
        saisie.getMesureMaturite().clear();
        saisie.getMesureMaturite().addAll(actuel.getMesureMaturite());
        saisie.getReleveMeteo().clear();
        saisie.getReleveMeteo().addAll(actuel.getReleveMeteo());
        return depots.vergers().enregistrer(saisie);
    }

    /** UC04 A2 : RG04.4 un verger qui a une récolte en cours ne peut pas être supprimé (E2). */
    public void supprimer(String idVerger, String idAgriculteur) {
        Verger v = idAgriculteur == null ? depots.vergers().exiger(idVerger, "Verger introuvable")
                : sonVerger(idVerger, idAgriculteur);
        boolean enCours = depots.recoltes().existe(r -> r.getIdVerger().equals(v.getId())
                && (r.getStatutDemande() == StatutDemande.EN_ATTENTE_VALIDATION
                || r.getStatutDemande() == StatutDemande.VALIDEE)
                && r.getStatut() != StatutRecolte.TERMINEE);
        if (enCours) {
            throw ErreurMetier.conflit(RECOLTE_EN_COURS);
        }
        depots.vergers().supprimer(v.getId());
    }

    /** Ajoute un relevé météo et / ou une mesure de maturité (service météo, ou maturité constatée, UC28). */
    public Verger enregistrerDonnees(String idVerger, ReleveMeteo releve, MesureMaturite mesure) {
        Verger v = depots.vergers().exiger(idVerger, "Verger introuvable");
        if (releve != null) {
            v.getReleveMeteo().add(releve);
            garderDerniers(v.getReleveMeteo());
        }
        if (mesure != null) {
            v.getMesureMaturite().add(mesure);
            garderDerniers(v.getMesureMaturite());
            v.setNiveauMaturite(mesure.getNiveau());
        }
        return depots.vergers().enregistrer(v);
    }

    /** Dernier relevé météo du verger (détail d'une demande, UC10). */
    public static Optional<ReleveMeteo> dernierReleve(Verger v) {
        return v.getReleveMeteo().stream().max(Comparator.comparing(ReleveMeteo::getDateHeure));
    }

    public static MesureMaturite mesure(int niveau, SourceMesure source) {
        MesureMaturite m = new MesureMaturite();
        m.setDateHeure(Horloge.maintenant());
        m.setNiveau(niveau);
        m.setSource(source);
        return m;
    }

    /** E06 : nom, superficie et position obligatoires (XSD), superficie > 0, variétés de la liste de référence. */
    private void controler(Verger v) {
        if (v.getSuperficie() == null || v.getSuperficie().signum() <= 0) {
            throw ErreurMetier.invalide(SUPERFICIE_INVALIDE);
        }
        for (String code : v.getVariete()) {
            if (!parametres.varieteConnue(code)) {
                throw ErreurMetier.invalide("Variété d'olive inconnue : " + code);
            }
        }
        for (Parcelle p : v.getParcelle()) {
            if (!parametres.varieteConnue(p.getVariete())) {
                throw ErreurMetier.invalide("Variété d'olive inconnue : " + p.getVariete());
            }
            if (p.getSuperficie().compareTo(v.getSuperficie()) > 0) {
                throw ErreurMetier.invalide("Superficie de la parcelle " + p.getNumero()
                        + " supérieure à celle du verger");
            }
        }
    }

    private static <T> void garderDerniers(List<T> liste) {
        while (liste.size() > HISTORIQUE) {
            liste.remove(0);
        }
    }
}
