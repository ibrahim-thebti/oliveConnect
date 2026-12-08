package tn.oliveconnect.echanges;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import jakarta.enterprise.context.ApplicationScoped;

import tn.oliveconnect.donnees.Configuration;

/**
 * Frontière InterfaceServiceMeteo (2.3), interface requise IFluxMeteo (3.2) : relevés météo et maturité
 * fournis en XML par le service météo / capteurs (simulé, §I.8).
 */
@ApplicationScoped
public class InterfaceServiceMeteo {

    /**
     * obtenirDonnees(position) : document « donneesMeteo » brut (non validé) pour une position.
     * @throws SourceIndisponible si le service ne répond pas
     */
    public String obtenirDonnees(BigDecimal latitude, BigDecimal longitude, String idVerger) throws SourceIndisponible {
        String url = Configuration.urlServiceMeteo() + "/donnees?latitude=" + latitude.toPlainString()
                + "&longitude=" + longitude.toPlainString()
                + (idVerger == null ? "" : "&idVerger=" + URLEncoder.encode(idVerger, StandardCharsets.UTF_8));
        return ClientSysteme.lire(url);
    }
}
