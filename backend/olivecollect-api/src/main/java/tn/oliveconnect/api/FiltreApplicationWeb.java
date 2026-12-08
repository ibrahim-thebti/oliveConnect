package tn.oliveconnect.api;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import tn.oliveconnect.donnees.Configuration;

/**
 * Applications React (olivecollect-web, olivecollect-intranet) servies par le même serveur (3.1) :
 * une adresse d'écran (par exemple /agriculteur) renvoie la page de l'application, qui affiche l'écran.
 * L'API (/api) et les fichiers (adresse avec une extension) passent sans changement.
 */
@WebFilter("/*")
public class FiltreApplicationWeb extends HttpFilter {

    @Override
    protected void doFilter(HttpServletRequest req, HttpServletResponse rep, FilterChain suite)
            throws IOException, ServletException {
        String chemin = req.getRequestURI().substring(req.getContextPath().length());
        if (chemin.startsWith("/api") || chemin.substring(chemin.lastIndexOf('/') + 1).contains(".")) {
            suite.doFilter(req, rep);
        } else if (chemin.startsWith("/intranet")) {
            if (!reseauLocal(req)) {
                rep.sendError(HttpServletResponse.SC_FORBIDDEN, "Application intranet : accès réservé au réseau de la coopérative");
                return;
            }
            req.getRequestDispatcher("/intranet.html").forward(req, rep);
        } else {
            req.getRequestDispatcher("/index.html").forward(req, rep);
        }
    }

    /**
     * §I.8 : l'application intranet n'est servie qu'au réseau local de la coopérative (adresses de bouclage et
     * privées). [D] OLIVECONNECT_INTRANET_OUVERT=true lève la restriction (démonstration à distance).
     * Les droits restent contrôlés par profil sur l'API (ENF5).
     */
    static boolean reseauLocal(HttpServletRequest req) {
        if (Configuration.intranetOuvertATous()) {
            return true;
        }
        try {
            InetAddress a = InetAddress.getByName(req.getRemoteAddr());
            return a.isLoopbackAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress();
        } catch (UnknownHostException e) {
            return false;
        }
    }
}
