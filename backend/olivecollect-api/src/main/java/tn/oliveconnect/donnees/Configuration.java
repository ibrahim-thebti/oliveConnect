package tn.oliveconnect.donnees;

/**
 * Paramètres de connexion à BaseX : variable d'environnement, sinon propriété système, sinon valeur par défaut
 * (développement). Le mot de passe n'a pas de valeur par défaut.
 */
public final class Configuration {

    private Configuration() {
    }

    /** URL de l'API REST de BaseX (IRestBaseX). */
    public static String urlBaseX() {
        return valeur("OLIVECONNECT_BASEX_URL", "oliveconnect.basex.url", "http://localhost:8984/rest");
    }

    public static String nomBase() {
        return valeur("OLIVECONNECT_BASEX_BASE", "oliveconnect.basex.base", "olivecollect");
    }

    public static String utilisateurBaseX() {
        return valeur("OLIVECONNECT_BASEX_UTILISATEUR", "oliveconnect.basex.utilisateur", "admin");
    }

    public static String motDePasseBaseX() {
        return valeur("OLIVECONNECT_BASEX_MOT_DE_PASSE", "oliveconnect.basex.motdepasse", "");
    }

    /** URL du service météo / capteurs simulé (IFluxMeteo, 3.2). */
    public static String urlServiceMeteo() {
        return valeur("OLIVECONNECT_METEO_URL", "oliveconnect.meteo.url", "http://localhost:9090/meteo");
    }

    /** URL du système du pressoir simulé (IFluxPressoir, 3.2). */
    public static String urlSystemePressoir() {
        return valeur("OLIVECONNECT_PRESSOIR_URL", "oliveconnect.pressoir.url",
                "http://localhost:9090/pressoir");
    }

    /**
     * [D] Clé partagée avec les systèmes externes pour transmettre un document (UC26) : en-tête
     * « X-Cle-Systeme ». Valeur de développement par défaut, à remplacer en production.
     */
    public static String cleSystemes() {
        return valeur("OLIVECONNECT_CLE_SYSTEMES", "oliveconnect.cle.systemes", "simulateurs-dev");
    }

    /** [D] Plages d'adresses du réseau local admises pour l'application intranet (§I.8). */
    public static boolean intranetOuvertATous() {
        return Boolean.parseBoolean(valeur("OLIVECONNECT_INTRANET_OUVERT", "oliveconnect.intranet.ouvert", "false"));
    }

    private static String valeur(String env, String propriete, String defaut) {
        String v = System.getenv(env);
        if (v == null || v.isBlank()) {
            v = System.getProperty(propriete);
        }
        return v == null || v.isBlank() ? defaut : v;
    }
}
