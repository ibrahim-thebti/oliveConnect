package tn.oliveconnect.simulateurs;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * Systèmes externes simulés (acteurs secondaires de la 2.2) :
 * <ul>
 *   <li>Service météo / capteurs (IFluxMeteo) : GET /meteo/donnees?latitude=&amp;longitude=&amp;idVerger= ->
 *       &lt;donneesMeteo&gt; ; POST /meteo/transmissions?idVerger=&amp;latitude=&amp;longitude= pousse un relevé vers
 *       OliveConnect (UC26, en-tête X-Cle-Systeme).</li>
 *   <li>Système du pressoir (IFluxPressoir) : GET /pressoir/capacites?pressoirs=a,b -> &lt;capacitesPressoirs&gt; ;
 *       POST /pressoir/bordereaux (UC19) ; POST /pressoir/capacites (UC20).</li>
 *   <li>GET / : page d'état ; POST /mode?meteo=valide|invalide&amp;pressoir=ok|panne pour démontrer UC26 E1
 *       (document invalide) et UC19 E1 (système du pressoir injoignable).</li>
 * </ul>
 * Configuration : SIMULATEURS_PORT (9090), OLIVECONNECT_URL (http://localhost:9081),
 * OLIVECONNECT_CLE_SYSTEMES (simulateurs-dev).
 */
public final class Simulateurs {

    private static final ZoneId FUSEAU = ZoneId.of("Africa/Tunis");
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ISO_OFFSET_DATE_TIME;
    private static final Pattern BALISE = Pattern.compile("<(?:\\w+:)?(idPressoir|date|capacite|idReception|poids|classeQualite|idBenne)>([^<]*)<");

    private volatile boolean meteoInvalide;
    private volatile boolean pressoirEnPanne;
    private final Map<String, String> capacites = new ConcurrentHashMap<>();
    private final List<String> journal = Collections.synchronizedList(new ArrayList<>());
    private final String urlOliveConnect;
    private final String cle;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    private Simulateurs(String urlOliveConnect, String cle) {
        this.urlOliveConnect = urlOliveConnect;
        this.cle = cle;
    }

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(env("SIMULATEURS_PORT", "9090"));
        Simulateurs s = new Simulateurs(env("OLIVECONNECT_URL", "http://localhost:9081"),
                env("OLIVECONNECT_CLE_SYSTEMES", "simulateurs-dev"));
        HttpServer serveur = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        serveur.createContext("/", s::traiter);
        serveur.setExecutor(Executors.newFixedThreadPool(4));
        serveur.start();
        System.out.println("Systèmes externes simulés : http://localhost:" + port + "/");
    }

    private static String env(String nom, String defaut) {
        String v = System.getenv(nom);
        return v == null || v.isBlank() ? defaut : v;
    }

    // ------------------------------------------------------------------------------------------ routage

    private void traiter(HttpExchange x) throws IOException {
        try (x) {
            String chemin = x.getRequestURI().getPath();
            String methode = x.getRequestMethod();
            Map<String, String> p = parametres(x.getRequestURI().getRawQuery());
            String corps = lireCorps(x.getRequestBody());
            switch (methode + " " + chemin) {
                case "GET /meteo/donnees" -> xml(x, 200, donneesMeteo(p));
                case "POST /meteo/transmissions" -> texte(x, 200, transmettre(p));
                case "GET /pressoir/capacites" -> {
                    if (pressoirEnPanne) {
                        texte(x, 503, "Système du pressoir indisponible (simulation)");
                    } else {
                        xml(x, 200, capacites(p.getOrDefault("pressoirs", "")));
                    }
                }
                case "POST /pressoir/bordereaux" -> recevoir(x, "Bordereau", corps);
                case "POST /pressoir/capacites" -> {
                    Map<String, String> v = valeurs(corps);
                    if (v.containsKey("idPressoir") && v.containsKey("capacite") && !pressoirEnPanne) {
                        capacites.put(v.get("idPressoir"), v.get("capacite"));
                    }
                    recevoir(x, "Capacité", corps);
                }
                case "POST /mode" -> {
                    if (p.containsKey("meteo")) {
                        meteoInvalide = "invalide".equals(p.get("meteo"));
                    }
                    if (p.containsKey("pressoir")) {
                        pressoirEnPanne = "panne".equals(p.get("pressoir"));
                    }
                    x.getResponseHeaders().set("Location", "/");
                    x.sendResponseHeaders(303, -1);
                }
                case "GET /" -> html(x, page());
                default -> texte(x, 404, "Ressource inconnue : " + methode + " " + chemin);
            }
        } catch (RuntimeException e) {
            texte(x, 400, "Requête invalide : " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------------------- service météo

    /** Relevé et maturité plausibles, stables pour un verger et une heure donnés. */
    String donneesMeteo(Map<String, String> p) {
        double lat = Double.parseDouble(p.getOrDefault("latitude", "34.74"));
        double lon = Double.parseDouble(p.getOrDefault("longitude", "10.76"));
        String idVerger = p.get("idVerger");
        OffsetDateTime maintenant = OffsetDateTime.now(FUSEAU).truncatedTo(ChronoUnit.HOURS);
        Random r = new Random(((idVerger == null ? "" : idVerger) + maintenant).hashCode());
        double temperature = 12 + r.nextInt(120) / 10.0;
        double pluie = r.nextInt(10) < 7 ? 0 : r.nextInt(150) / 10.0;
        int humidite = 45 + r.nextInt(45);
        // Maturité croissante pendant la campagne (début au 15 octobre) avec un écart propre au verger
        long jours = ChronoUnit.DAYS.between(LocalDate.of(maintenant.getYear() - (maintenant.getMonthValue() < 9 ? 1 : 0), 10, 15),
                maintenant.toLocalDate());
        int ecart = Math.floorMod((idVerger == null ? "" : idVerger).hashCode(), 30) - 15;
        int maturite = (int) Math.max(0, Math.min(100, 20 + jours + ecart));
        journal.add(horodatage() + " Météo : relevé fourni" + (idVerger == null ? "" : " pour " + idVerger)
                + (meteoInvalide ? " (INVALIDE)" : ""));
        StringBuilder s = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                .append("<donneesMeteo xmlns=\"http://oliveconnect.tn/vergers\">\n")
                .append("    <latitude>").append(lat).append("</latitude>\n")
                .append("    <longitude>").append(lon).append("</longitude>\n");
        if (idVerger != null && !idVerger.isBlank()) {
            s.append("    <idVerger>").append(echapper(idVerger)).append("</idVerger>\n");
        }
        s.append("    <releveMeteo>\n")
                .append("        <dateHeure>").append(maintenant.format(HEURE)).append("</dateHeure>\n")
                .append("        <temperature>").append(String.format(Locale.ROOT, "%.1f", temperature)).append("</temperature>\n")
                // Mode « invalide » : pluie négative, rejetée par le schéma XSD (QuantitePositiveOuNulle)
                .append("        <pluie>").append(meteoInvalide ? "-3" : String.format(Locale.ROOT, "%.1f", pluie)).append("</pluie>\n")
                .append("        <humidite>").append(humidite).append("</humidite>\n")
                .append("    </releveMeteo>\n")
                .append("    <mesureMaturite>\n")
                .append("        <dateHeure>").append(maintenant.format(HEURE)).append("</dateHeure>\n")
                .append("        <niveau>").append(maturite).append("</niveau>\n")
                .append("        <source>CAPTEUR</source>\n")
                .append("    </mesureMaturite>\n")
                .append("</donneesMeteo>\n");
        return s.toString();
    }

    /** UC26 : le service météo transmet de lui-même un document à OliveConnect. */
    private String transmettre(Map<String, String> p) {
        String doc = donneesMeteo(p);
        HttpRequest req = HttpRequest.newBuilder(URI.create(urlOliveConnect + "/api/echanges/documents?source=meteo"))
                .timeout(Duration.ofSeconds(8)).header("Content-Type", "application/xml; charset=UTF-8")
                .header("X-Cle-Systeme", cle).POST(HttpRequest.BodyPublishers.ofString(doc, StandardCharsets.UTF_8))
                .build();
        try {
            HttpResponse<String> r = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            journal.add(horodatage() + " Météo : document transmis à OliveConnect -> " + r.statusCode());
            return "OliveConnect a répondu " + r.statusCode() + "\n" + r.body();
        } catch (IOException e) {
            journal.add(horodatage() + " Météo : OliveConnect injoignable");
            return "OliveConnect injoignable : " + e.getMessage();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Interrompu";
        }
    }

    // ---------------------------------------------------------------------------- système du pressoir

    private String capacites(String liste) {
        StringBuilder s = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                .append("<capacitesPressoirs xmlns=\"http://oliveconnect.tn/pressoirs\">\n");
        String aujourdhui = LocalDate.now(FUSEAU).toString();
        for (String id : liste.split(",")) {
            if (id.isBlank()) {
                continue;
            }
            String cap = capacites.getOrDefault(id.trim(), id.contains("sfax") ? "20000" : "10000");
            s.append("    <capacitePressoir>\n")
                    .append("        <idPressoir>").append(echapper(id.trim())).append("</idPressoir>\n")
                    .append("        <date>").append(aujourdhui).append("</date>\n")
                    .append("        <capacite>").append(cap).append("</capacite>\n")
                    .append("    </capacitePressoir>\n");
        }
        journal.add(horodatage() + " Pressoir : capacités fournies (" + liste + ")");
        return s.append("</capacitesPressoirs>\n").toString();
    }

    private void recevoir(HttpExchange x, String type, String corps) throws IOException {
        if (pressoirEnPanne) {
            journal.add(horodatage() + " Pressoir : " + type + " refusé (panne simulée)");
            texte(x, 503, "Système du pressoir indisponible (simulation)");
            return;
        }
        journal.add(horodatage() + " Pressoir : " + type + " reçu " + valeurs(corps));
        texte(x, 200, type + " reçu");
    }

    private static Map<String, String> valeurs(String xml) {
        Map<String, String> v = new LinkedHashMap<>();
        Matcher m = BALISE.matcher(xml == null ? "" : xml);
        while (m.find()) {
            v.putIfAbsent(m.group(1), m.group(2));
        }
        return v;
    }

    // ------------------------------------------------------------------------------------- page d'état

    private String page() {
        StringBuilder s = new StringBuilder("""
                <!DOCTYPE html><html lang="fr"><head><meta charset="UTF-8"><title>Systèmes externes simulés</title>
                <style>body{font-family:system-ui,sans-serif;max-width:900px;margin:2rem auto;padding:0 1rem}
                form{display:inline-block;margin:.2rem}li{font-family:monospace;font-size:.9rem}</style></head><body>
                <h1>Systèmes externes simulés — OliveConnect</h1>
                """);
        s.append("<p>Service météo / capteurs : documents <strong>").append(meteoInvalide ? "invalides" : "valides")
                .append("</strong>. Système du pressoir : <strong>").append(pressoirEnPanne ? "en panne" : "disponible")
                .append("</strong>.</p>");
        s.append(bouton("meteo=valide", "Météo : documents valides")).append(bouton("meteo=invalide", "Météo : documents invalides"))
                .append(bouton("pressoir=ok", "Pressoir : disponible")).append(bouton("pressoir=panne", "Pressoir : en panne"));
        s.append("<form method=\"post\" action=\"/meteo/transmissions?idVerger=v-zitouna&amp;latitude=34.7612&amp;longitude=10.7021\">")
                .append("<button>Transmettre un relevé (verger Zitouna) à OliveConnect</button></form>");
        s.append("<h2>Journal</h2><ul>");
        synchronized (journal) {
            for (int i = journal.size() - 1; i >= Math.max(0, journal.size() - 50); i--) {
                s.append("<li>").append(echapper(journal.get(i))).append("</li>");
            }
        }
        return s.append("</ul></body></html>").toString();
    }

    private static String bouton(String requete, String libelle) {
        return "<form method=\"post\" action=\"/mode?" + requete + "\"><button>" + libelle + "</button></form>";
    }

    // ------------------------------------------------------------------------------------------ outils

    private static String horodatage() {
        return OffsetDateTime.now(FUSEAU).truncatedTo(ChronoUnit.SECONDS).toLocalDateTime().toString();
    }

    private static String echapper(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static Map<String, String> parametres(String requete) {
        Map<String, String> p = new LinkedHashMap<>();
        if (requete == null) {
            return p;
        }
        for (String paire : requete.split("&")) {
            int i = paire.indexOf('=');
            if (i > 0) {
                p.put(URLDecoder.decode(paire.substring(0, i), StandardCharsets.UTF_8),
                        URLDecoder.decode(paire.substring(i + 1), StandardCharsets.UTF_8));
            }
        }
        return p;
    }

    private static String lireCorps(InputStream in) throws IOException {
        return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }

    private static void xml(HttpExchange x, int code, String contenu) throws IOException {
        envoyer(x, code, "application/xml; charset=UTF-8", contenu);
    }

    private static void texte(HttpExchange x, int code, String contenu) throws IOException {
        envoyer(x, code, "text/plain; charset=UTF-8", contenu);
    }

    private static void html(HttpExchange x, String contenu) throws IOException {
        envoyer(x, 200, "text/html; charset=UTF-8", contenu);
    }

    private static void envoyer(HttpExchange x, int code, String type, String contenu) throws IOException {
        byte[] octets = contenu.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().set("Content-Type", type);
        x.sendResponseHeaders(code, octets.length);
        try (OutputStream out = x.getResponseBody()) {
            out.write(octets);
        }
    }
}
