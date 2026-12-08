package tn.oliveconnect.parametres;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import tn.oliveconnect.alertes.TypeAlerte;
import tn.oliveconnect.commun.Parametres;
import tn.oliveconnect.commun.Reference;
import tn.oliveconnect.donnees.Depots;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.metier.Horloge;

/**
 * UC22 « Paramétrer le système » (écran E24) : listes de référence (variétés d'olives, libellés des types
 * d'alerte, classes de qualité), seuil de maturité, fréquence des imports XML, contenus d'aide.
 * [D] Contrôle « Paramétrage » de la Console d'administration, placé côté serveur avec les Services REST.
 */
@ApplicationScoped
public class GestionnaireParametres {

    static final String HORS_PLAGE = "Valeur hors plage";

    @Inject
    Depots depots;

    public GestionnaireParametres() {
    }

    public GestionnaireParametres(Depots depots) {
        this.depots = depots;
    }

    public Parametres parametres() {
        return depots.parametres().lire(Depots.PARAMETRES)
                .orElseThrow(() -> new IllegalStateException("Paramètres absents : charger database/initialiser.bxs"));
    }

    /**
     * UC22 étapes 3-4 : valide, enregistre et applique. E1 « Valeur hors plage » avec la plage autorisée
     * (les bornes de type sont aussi contrôlées par le schéma XSD avant cet appel).
     * RG22.2 [H] la modification est historisée (auteur, date, éléments changés).
     */
    public Parametres modifier(Parametres nouveaux, String auteur) {
        Parametres actuels = parametres();
        if (nouveaux.getSeuilMaturite() < 0 || nouveaux.getSeuilMaturite() > 100) {
            throw new ErreurMetier(ErreurMetier.Nature.INVALIDE, HORS_PLAGE, List.of("Seuil de maturité : 0 à 100 %"));
        }
        if (nouveaux.getFrequenceImportHeures().signum() <= 0
                || nouveaux.getFrequenceImportHeures().intValue() > 24 * 7) {
            throw new ErreurMetier(ErreurMetier.Nature.INVALIDE, HORS_PLAGE,
                    List.of("Fréquence des imports : 1 à 168 heures (RG22.1)"));
        }
        codesUniques(nouveaux.getVariete(), "Variétés");
        codesUniques(nouveaux.getClasseQualite(), "Classes de qualité");
        // Types d'alerte : les codes sont fixés par RG07.1, seuls les libellés changent
        Set<String> attendus = new HashSet<>();
        for (TypeAlerte t : TypeAlerte.values()) {
            attendus.add(t.value());
        }
        Set<String> recus = new HashSet<>();
        nouveaux.getTypeAlerte().forEach(r -> recus.add(r.getCode()));
        if (!recus.equals(attendus)) {
            throw new ErreurMetier(ErreurMetier.Nature.INVALIDE, HORS_PLAGE,
                    List.of("Types d'alerte : maturité optimale, pluie, ravageurs, autre (RG07.1)"));
        }
        List<String> changes = changements(actuels, nouveaux);
        nouveaux.getModification().clear();
        nouveaux.getModification().addAll(actuels.getModification());
        if (!changes.isEmpty()) {
            nouveaux.getModification().add(Horloge.evenement(auteur + " : " + String.join(", ", changes)));
        }
        return depots.parametres().enregistrer(nouveaux);
    }

    public boolean qualiteConnue(String code) {
        return parametres().getClasseQualite().stream().anyMatch(r -> r.getCode().equals(code));
    }

    public boolean varieteConnue(String code) {
        return parametres().getVariete().stream().anyMatch(r -> r.getCode().equals(code));
    }

    private static void codesUniques(List<Reference> liste, String nom) {
        Set<String> vus = new HashSet<>();
        for (Reference r : liste) {
            if (!vus.add(r.getCode())) {
                throw new ErreurMetier(ErreurMetier.Nature.INVALIDE, HORS_PLAGE,
                        List.of(nom + " : code « " + r.getCode() + " » en double"));
            }
        }
    }

    private static List<String> changements(Parametres a, Parametres n) {
        List<String> c = new java.util.ArrayList<>();
        if (!memes(a.getVariete(), n.getVariete())) {
            c.add("variétés");
        }
        if (!memes(a.getTypeAlerte(), n.getTypeAlerte())) {
            c.add("types d'alerte");
        }
        if (!memes(a.getClasseQualite(), n.getClasseQualite())) {
            c.add("classes de qualité");
        }
        if (a.getSeuilMaturite() != n.getSeuilMaturite()) {
            c.add("seuil de maturité " + a.getSeuilMaturite() + " -> " + n.getSeuilMaturite());
        }
        if (!a.getFrequenceImportHeures().equals(n.getFrequenceImportHeures())) {
            c.add("fréquence des imports " + a.getFrequenceImportHeures() + " h -> " + n.getFrequenceImportHeures() + " h");
        }
        if (a.getRubrique().size() != n.getRubrique().size()
                || !a.getRubrique().stream().map(r -> r.getEcran() + r.getTitre() + r.getTexte()).toList()
                .equals(n.getRubrique().stream().map(r -> r.getEcran() + r.getTitre() + r.getTexte()).toList())) {
            c.add("aide");
        }
        return c;
    }

    private static boolean memes(List<Reference> a, List<Reference> b) {
        return a.stream().map(r -> r.getCode() + "=" + r.getLibelle()).toList()
                .equals(b.stream().map(r -> r.getCode() + "=" + r.getLibelle()).toList());
    }
}
