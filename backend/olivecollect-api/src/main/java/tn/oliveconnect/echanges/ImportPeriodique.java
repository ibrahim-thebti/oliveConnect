package tn.oliveconnect.echanges;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import tn.oliveconnect.parametres.GestionnaireParametres;
import tn.oliveconnect.pressoirs.GestionnairePressoirs;

/**
 * Imports périodiques de UC23 « Superviser les imports/exports XML », déclenchés par le temps : toutes les
 * frequenceImportHeures (paramètre UC22), import météo / capteurs et capacités des pressoirs, puis nouvel essai
 * des bordereaux de réception non transmis (UC19 E1).
 * [D] Minuterie vérifiée chaque minute, la fréquence étant relue à chaque cycle (modifiable sans redémarrage) ;
 * désactivable par OLIVECONNECT_IMPORT_PERIODIQUE=false (tests, démonstration).
 */
@ApplicationScoped
public class ImportPeriodique {

    private static final Logger LOG = Logger.getLogger(ImportPeriodique.class.getName());

    @Inject
    GestionnaireEchangesXML echanges;
    @Inject
    GestionnaireParametres parametres;
    @Inject
    GestionnairePressoirs pressoirs;

    private ScheduledExecutorService minuterie;
    private volatile Instant dernierCycle = Instant.now();

    void demarrer(@Observes @Initialized(ApplicationScoped.class) Object evenement) {
        String actif = System.getenv("OLIVECONNECT_IMPORT_PERIODIQUE");
        if ("false".equalsIgnoreCase(actif)) {
            LOG.info("Import périodique désactivé");
            return;
        }
        minuterie = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "oliveconnect-import");
            t.setDaemon(true);
            return t;
        });
        minuterie.scheduleAtFixedRate(this::verifier, 1, 1, TimeUnit.MINUTES);
    }

    private void verifier() {
        try {
            long heures = parametres.parametres().getFrequenceImportHeures().longValue();
            if (Duration.between(dernierCycle, Instant.now()).compareTo(Duration.ofHours(heures)) >= 0) {
                cycle();
            }
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Import périodique : " + e.getMessage(), e);
        }
    }

    /** Résultat d'un cycle : documents importés pendant ce cycle et bordereaux retransmis. */
    public record Cycle(List<DocumentXML> documents, int bordereaux) { }

    /** Un cycle complet ; aussi déclenché manuellement par l'Administrateur (E25 « Lancer l'import »). */
    public Cycle cycle() {
        dernierCycle = Instant.now();
        List<DocumentXML> documents = echanges.importer(null);
        int bordereaux = pressoirs.retransmettreBordereaux();
        LOG.info("Import périodique : " + documents.size() + " document(s), " + bordereaux + " bordereau(x) retransmis");
        return new Cycle(documents, bordereaux);
    }

    @PreDestroy
    void arreter() {
        if (minuterie != null) {
            minuterie.shutdownNow();
        }
    }
}
