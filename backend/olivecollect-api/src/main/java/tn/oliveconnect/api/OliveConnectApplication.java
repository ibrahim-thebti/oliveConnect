package tn.oliveconnect.api;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

/**
 * Composant « Services REST » (3.2) : point d'entrée unique du serveur, interface fournie IApiRest.
 * Toutes les ressources sont publiées sous /api et échangent des documents XML (Partie 3 §1).
 */
@ApplicationPath("api")
public class OliveConnectApplication extends Application {
}
