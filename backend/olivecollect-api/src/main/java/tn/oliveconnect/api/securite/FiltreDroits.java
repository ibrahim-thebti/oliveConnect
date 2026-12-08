package tn.oliveconnect.api.securite;

import java.util.Arrays;

import jakarta.annotation.Priority;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response.Status;
import jakarta.ws.rs.ext.Provider;

import tn.oliveconnect.api.Reponses;

/**
 * ENF5 « Sécurité et droits par profil » : réalisé par les Services REST (traçabilité 3.2).
 * 401 sans session ; 403 si le profil n'est pas autorisé.
 */
@Provider
@ProfilsAutorises
@Priority(Priorities.AUTHORIZATION)
public class FiltreDroits implements ContainerRequestFilter {

    @Context
    ResourceInfo ressource;

    @Context
    HttpServletRequest requete;

    @Override
    public void filter(ContainerRequestContext ctx) {
        SessionUtilisateur session = SessionUtilisateur.courante(requete);
        if (session == null) {
            ctx.abortWith(Reponses.erreur(Status.UNAUTHORIZED, "Connexion requise"));
            return;
        }
        ProfilsAutorises regle = ressource.getResourceMethod().getAnnotation(ProfilsAutorises.class);
        if (regle == null) {
            regle = ressource.getResourceClass().getAnnotation(ProfilsAutorises.class);
        }
        if (regle != null && regle.value().length > 0
                && Arrays.stream(regle.value()).noneMatch(p -> p == session.profil())) {
            ctx.abortWith(Reponses.erreur(Status.FORBIDDEN, "Accès non autorisé pour ce profil"));
        }
    }
}
