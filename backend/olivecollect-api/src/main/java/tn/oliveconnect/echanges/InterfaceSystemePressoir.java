package tn.oliveconnect.echanges;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;

import tn.oliveconnect.donnees.Configuration;

/**
 * Frontière InterfaceSystemePressoir (2.3), interface requise IFluxPressoir (3.2) : capacités de traitement
 * (import) ; bordereaux de réception et capacités communiquées (export) — Partie 3 §2.5.
 */
@ApplicationScoped
public class InterfaceSystemePressoir {

    /** recupererDocuments() : document « capacitesPressoirs » brut pour les pressoirs donnés. */
    public String recupererCapacites(List<String> idsPressoirs) throws SourceIndisponible {
        return ClientSysteme.lire(Configuration.urlSystemePressoir() + "/capacites?pressoirs="
                + URLEncoder.encode(String.join(",", idsPressoirs), StandardCharsets.UTF_8));
    }

    /** UC19 : transmettre le bordereau de réception validé. */
    public void transmettreBordereau(String documentXml) throws SourceIndisponible {
        ClientSysteme.transmettre(Configuration.urlSystemePressoir() + "/bordereaux", documentXml);
    }

    /** UC20 : transmettre le document de capacité validé. */
    public void transmettreCapacite(String documentXml) throws SourceIndisponible {
        ClientSysteme.transmettre(Configuration.urlSystemePressoir() + "/capacites", documentXml);
    }
}
