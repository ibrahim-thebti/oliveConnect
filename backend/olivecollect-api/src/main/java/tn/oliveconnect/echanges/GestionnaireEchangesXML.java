package tn.oliveconnect.echanges;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import tn.oliveconnect.alertes.PasserelleNotification;
import tn.oliveconnect.commun.Parametres;
import tn.oliveconnect.commun.Reference;
import tn.oliveconnect.comptes.Agriculteur;
import tn.oliveconnect.comptes.Profil;
import tn.oliveconnect.donnees.Depots;
import tn.oliveconnect.donnees.Identifiants;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.metier.Horloge;
import tn.oliveconnect.parametres.GestionnaireParametres;
import tn.oliveconnect.pressoirs.CapacitePressoir;
import tn.oliveconnect.pressoirs.CapacitesPressoirs;
import tn.oliveconnect.pressoirs.CapaciteTraitement;
import tn.oliveconnect.pressoirs.Pressoir;
import tn.oliveconnect.ressources.Ressource;
import tn.oliveconnect.suivi.GestionnaireSuivi;
import tn.oliveconnect.vergers.DonneesMeteo;
import tn.oliveconnect.vergers.GestionnaireVergers;
import tn.oliveconnect.vergers.ServiceGeolocalisation;
import tn.oliveconnect.vergers.Verger;
import tn.oliveconnect.xml.RapportValidation;
import tn.oliveconnect.xml.SerialiseurXML;
import tn.oliveconnect.xml.ValidateurXSD;

/**
 * Contrôle GestionnaireEchangesXML (2.3) : UC23 « Superviser les imports/exports XML » (E25) et UC26 « Valider
 * un document XML » (cas inclus par UC07, UC13, UC19, UC20, UC23).
 * RG23.1 / RG26.1 : aucun document n'est chargé ni transmis sans validation XSD ; chaque échange est journalisé
 * (DocumentXML) avec son rapport d'erreurs (ligne, message, RG26.2).
 * <p>
 * [D] Placé dans olivecollect-api (et non dans olivecollect-xml) : il charge les données en base, alors que le
 * paquetage Échanges XML de la 2.4 ne dépend d'aucun paquetage métier ; SerialiseurXML et ValidateurXSD restent
 * dans olivecollect-xml.
 */
@ApplicationScoped
public class GestionnaireEchangesXML {

    private static final Logger LOG = Logger.getLogger(GestionnaireEchangesXML.class.getName());
    private static final Pattern RACINE = Pattern.compile("<(?![?!])(?:[A-Za-z_][\\w.-]*:)?([A-Za-z_][\\w.-]*)");
    private static final int JOURNAL_MAX = 200;

    public static final String SOURCE_METEO = "Service météo / capteurs";
    public static final String SOURCE_PRESSOIR = "Système du pressoir";
    public static final String SOURCE_REFERENTIELS = "Référentiels";
    public static final String SOURCE_OLIVECONNECT = "OliveConnect";

    private final ValidateurXSD validateur = new ValidateurXSD();
    private final SerialiseurXML serialiseur = new SerialiseurXML();

    @Inject
    Depots depots;
    @Inject
    InterfaceServiceMeteo meteo;
    @Inject
    InterfaceSystemePressoir systemePressoir;
    @Inject
    GestionnaireVergers vergers;
    @Inject
    GestionnaireParametres parametres;
    @Inject
    GestionnaireSuivi suivi;
    @Inject
    PasserelleNotification passerelle;

    /** Résultat d'un document produit par le système : texte XML et rapport de validation (UC26). */
    public record Produit(String xml, DocumentXML document) {
        public boolean valide() {
            return document.isValide();
        }
    }

    // --------------------------------------------------------------------------------------------- journal

    /** journal() : DocumentXML.listerRecents(), du plus récent au plus ancien (sans le contenu). */
    public List<DocumentXML> journal() {
        return depots.documents().tous().stream()
                .sorted(Comparator.comparing(DocumentXML::getDateHeure).reversed())
                .limit(JOURNAL_MAX)
                .map(d -> {
                    d.setContenu(null);
                    return d;
                }).toList();
    }

    public DocumentXML document(String id) {
        return depots.documents().exiger(id, "Document introuvable");
    }

    /** DocumentXML.creer + journaliser(sens, valide, rapport). */
    public DocumentXML journaliser(String typeDocument, String source, Sens sens, String contenu,
                                   RapportValidation rapport) {
        DocumentXML d = new DocumentXML();
        d.setId(Identifiants.nouveau("d"));
        d.setTypeDocument(typeDocument == null || typeDocument.isBlank() ? "inconnu" : typeDocument);
        d.setSource(source);
        d.setSens(sens);
        d.setDateHeure(Horloge.maintenant());
        d.setValide(rapport.valide());
        d.getErreur().addAll(rapport.erreurs());
        d.setContenu(contenu);
        return depots.documents().enregistrer(d);
    }

    /**
     * UC26 pour un document produit par le système (alerte UC07, bordereau UC19, capacité UC20, rapport UC13) :
     * sérialiser, valider, journaliser.
     */
    public Produit produire(Object racineJaxb, String typeDocument, Sens sens) {
        String xml = serialiseur.serialiser(racineJaxb);
        RapportValidation r = validateur.valider(xml, typeDocument);
        DocumentXML d = journaliser(typeDocument, SOURCE_OLIVECONNECT, sens, xml, r);
        if (!r.valide()) {
            signalerAuxAdministrateurs(d);
        }
        return new Produit(xml, d);
    }

    // --------------------------------------------------------------------------------------------- imports

    /**
     * importer() : récupère les documents du service météo / capteurs (un par verger) et du système du pressoir,
     * valide chacun (UC26) et ne charge que les documents valides (E1). E2 : source indisponible journalisée.
     */
    public List<DocumentXML> importer(String source) {
        List<DocumentXML> rapport = new ArrayList<>();
        boolean tout = source == null || source.isBlank();
        if (tout || "meteo".equals(source)) {
            rapport.addAll(importerMeteo());
        }
        if (tout || "pressoir".equals(source)) {
            rapport.add(importerCapacites());
        }
        return rapport;
    }

    private List<DocumentXML> importerMeteo() {
        List<DocumentXML> rapport = new ArrayList<>();
        for (Verger v : vergers.tous()) {
            String xml;
            try {
                xml = meteo.obtenirDonnees(v.getLatitude(), v.getLongitude(), v.getId());
            } catch (SourceIndisponible e) {
                rapport.add(echec("donneesMeteo", SOURCE_METEO, e));
                break;
            }
            rapport.add(recevoirEtCharger(xml, SOURCE_METEO, Sens.IMPORT));
        }
        return rapport;
    }

    private DocumentXML importerCapacites() {
        List<String> ids = depots.pressoirs().tous().stream().map(Pressoir::getId).toList();
        try {
            return recevoirEtCharger(systemePressoir.recupererCapacites(ids), SOURCE_PRESSOIR, Sens.IMPORT);
        } catch (SourceIndisponible e) {
            return echec("capacitesPressoirs", SOURCE_PRESSOIR, e);
        }
    }

    /**
     * UC26 : recevoir(documentXML) transmis par un système externe ; valide, journalise et charge.
     * E1 : document invalide rejeté, rapport journalisé et signalé à l'Administrateur.
     */
    public DocumentXML recevoir(String xml, String source) {
        return recevoirEtCharger(xml, source, Sens.RECU);
    }

    private DocumentXML recevoirEtCharger(String xml, String source, Sens sens) {
        String type = racine(xml);
        RapportValidation r = validateur.valider(xml, null);
        if (r.valide() && !List.of("donneesMeteo", "capacitesPressoirs", "capacitePressoir").contains(type)) {
            r = new RapportValidation(false, List.of("Type de document non attendu de " + source + " : " + type));
        }
        DocumentXML d = journaliser(type, source, sens, xml, r);
        if (!d.isValide()) {
            signalerAuxAdministrateurs(d);
            return d;
        }
        try {
            switch (type) {
                case "donneesMeteo" -> chargerMeteo(serialiseur.deserialiser(xml, DonneesMeteo.class));
                case "capacitesPressoirs" ->
                        serialiseur.deserialiser(xml, CapacitesPressoirs.class).getCapacitePressoir()
                                .forEach(this::chargerCapacite);
                default -> chargerCapacite(serialiseur.deserialiser(xml, CapacitePressoir.class));
            }
        } catch (ErreurMetier e) {
            d.setValide(false);
            d.getErreur().add("Document valide mais non chargé : " + e.getMessage());
            depots.documents().enregistrer(d);
        }
        return d;
    }

    /** Données météo / maturité : verger désigné, ou à défaut le plus proche de la position. */
    private void chargerMeteo(DonneesMeteo m) {
        String id = m.getIdVerger();
        if (id == null || vergers.verger(id).isEmpty()) {
            id = ServiceGeolocalisation.plusProche(m.getLatitude().doubleValue(), m.getLongitude().doubleValue(),
                    vergers.tous()).map(Verger::getId)
                    .orElseThrow(() -> ErreurMetier.invalide("Aucun verger pour cette position"));
        }
        vergers.enregistrerDonnees(id, m.getReleveMeteo(), m.getMesureMaturite());
    }

    /** RG20.2 : la capacité d'une date remplace la précédente pour cette date. */
    public void chargerCapacite(CapacitePressoir c) {
        Pressoir p = depots.pressoirs().exiger(c.getIdPressoir(), "Pressoir inconnu : " + c.getIdPressoir());
        p.getCapaciteTraitement().removeIf(x -> x.getDate().equals(c.getDate()));
        CapaciteTraitement t = new CapaciteTraitement();
        t.setDate(c.getDate());
        t.setCapacite(c.getCapacite());
        p.getCapaciteTraitement().add(t);
        p.getCapaciteTraitement().sort(Comparator.comparing(CapaciteTraitement::getDate));
        p.setCapaciteDisponible(null);
        depots.pressoirs().enregistrer(p);
    }

    /**
     * Import d'un document de référentiels (RG23.2 : variétés, vergers et leurs parcelles, pressoirs, ressources),
     * déposé par l'Administrateur (E25, source « référentiels ») : validé, journalisé, puis chargé.
     */
    public DocumentXML importerReferentiels(String xml) {
        RapportValidation r = validateur.valider(xml, "referentiels");
        DocumentXML d = journaliser("referentiels", SOURCE_REFERENTIELS, Sens.IMPORT, xml, r);
        if (!r.valide()) {
            return d;
        }
        Referentiels ref = serialiseur.deserialiser(xml, Referentiels.class);
        List<String> refus = new ArrayList<>();
        if (!ref.getVariete().isEmpty()) {
            Parametres p = parametres.parametres();
            for (Reference v : ref.getVariete()) {
                p.getVariete().removeIf(x -> x.getCode().equals(v.getCode()));
                p.getVariete().add(v);
            }
            parametres.modifier(p, "Import des référentiels");
        }
        for (Verger v : ref.getVerger()) {
            if (v.getId() == null || v.getIdAgriculteur() == null
                    || !(depots.utilisateurs().lire(v.getIdAgriculteur()).orElse(null) instanceof Agriculteur)) {
                refus.add("Verger « " + v.getNom() + " » : id et agriculteur existant obligatoires");
                continue;
            }
            depots.vergers().enregistrer(v);
        }
        for (Pressoir p : ref.getPressoir()) {
            if (p.getId() == null) {
                refus.add("Pressoir « " + p.getNom() + " » : id obligatoire");
                continue;
            }
            depots.pressoirs().enregistrer(p);
        }
        for (Ressource res : ref.getUneRessource()) {
            depots.ressources().enregistrer(res);
        }
        if (!refus.isEmpty()) {
            d.getErreur().addAll(refus);
            depots.documents().enregistrer(d);
        }
        return d;
    }

    // --------------------------------------------------------------------------------------------- exports

    /** UC23 A1 : exporter(typeDonnees) — référentiels ou bilan de campagne ; document validé (UC26). */
    public Produit exporter(String typeDonnees) {
        return switch (typeDonnees) {
            case "referentiels" -> {
                Referentiels ref = new Referentiels();
                ref.getVariete().addAll(parametres.parametres().getVariete());
                depots.vergers().tous().forEach(v -> {
                    v.getMesureMaturite().clear();
                    v.getReleveMeteo().clear();
                    v.setNiveauMaturite(null);
                    ref.getVerger().add(v);
                });
                depots.pressoirs().tous().forEach(p -> {
                    p.setCapaciteDisponible(null);
                    ref.getPressoir().add(p);
                });
                ref.getUneRessource().addAll(depots.ressources().tous());
                yield produire(ref, "referentiels", Sens.EXPORT);
            }
            case "bilan" -> produire(suivi.tableauBord(null, null, null, null), "tableauBord", Sens.EXPORT);
            default -> throw ErreurMetier.invalide("Type d'export inconnu : " + typeDonnees);
        };
    }

    // --------------------------------------------------------------------------------------------- outils

    private DocumentXML echec(String type, String source, SourceIndisponible e) {
        LOG.log(Level.WARNING, "{0} : {1}", new Object[] {source, e.getMessage()});
        DocumentXML d = journaliser(type, source, Sens.IMPORT, null, new RapportValidation(false,
                List.of("Source indisponible : nouvel essai au prochain cycle (" + e.getMessage() + ")")));
        return d;
    }

    private void signalerAuxAdministrateurs(DocumentXML d) {
        passerelle.diffuserAuProfil(Profil.ADMINISTRATEUR, "Document XML invalide",
                "Document « " + d.getTypeDocument() + " » (" + d.getSource() + ") rejeté : "
                        + String.join(" ; ", d.getErreur()), "/administration/echanges");
    }

    /** Nom local de l'élément racine (pour le journal ; la validation reste celle du XSD). */
    public static String racine(String xml) {
        String s = xml == null ? "" : xml.replaceAll("(?s)<!--.*?-->", "");
        Matcher m = RACINE.matcher(s);
        return m.find() ? m.group(1) : "inconnu";
    }
}
