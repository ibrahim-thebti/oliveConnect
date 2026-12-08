package tn.oliveconnect.echanges;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Appels HTTPS / REST vers un système externe (chemins de communication de la 3.1) : documents XML.
 * Toute panne (réseau, code HTTP d'erreur) devient {@link SourceIndisponible} (UC23 E2, UC19 E1).
 */
final class ClientSysteme {

    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    private ClientSysteme() {
    }

    static String lire(String url) throws SourceIndisponible {
        return envoyer(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8))
                .header("Accept", "application/xml").GET().build());
    }

    static String transmettre(String url, String documentXml) throws SourceIndisponible {
        return envoyer(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8))
                .header("Content-Type", "application/xml; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(documentXml, StandardCharsets.UTF_8)).build());
    }

    private static String envoyer(HttpRequest requete) throws SourceIndisponible {
        try {
            HttpResponse<String> r = CLIENT.send(requete, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (r.statusCode() / 100 != 2) {
                throw new SourceIndisponible("Réponse " + r.statusCode() + " de " + requete.uri());
            }
            return r.body();
        } catch (IOException e) {
            throw new SourceIndisponible("Système injoignable : " + requete.uri());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SourceIndisponible("Appel interrompu : " + requete.uri());
        }
    }
}
