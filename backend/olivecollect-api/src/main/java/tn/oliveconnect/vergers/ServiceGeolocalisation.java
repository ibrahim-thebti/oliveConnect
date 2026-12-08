package tn.oliveconnect.vergers;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;

/**
 * Contrôle ServiceGeolocalisation (2.3) : proposerPosition(), cas inclus UC25 « Géolocaliser le verger ».
 * La position GPS est lue par le navigateur du téléphone (API de géolocalisation HTML5, 3.1) et transmise ;
 * le service propose cette position et le verger le plus proche, ou à défaut (A1 : GPS indisponible ou refusé)
 * la position enregistrée du verger. RG25.2 : proposée, jamais imposée (l'agriculteur peut la corriger, A2).
 */
@ApplicationScoped
public class ServiceGeolocalisation {

    public PositionProposee proposerPosition(DemandePosition demande, List<Verger> vergers) {
        PositionProposee p = new PositionProposee();
        if (demande.getLatitude() != null && demande.getLongitude() != null) {
            p.setLatitude(demande.getLatitude());
            p.setLongitude(demande.getLongitude());
            p.setSource(SourcePosition.GPS);
            plusProche(demande.getLatitude().doubleValue(), demande.getLongitude().doubleValue(), vergers)
                    .ifPresent(v -> {
                        p.setIdVerger(v.getId());
                        p.setNomVerger(v.getNom());
                    });
            return p;
        }
        Verger v = vergers.stream().filter(x -> x.getId().equals(demande.getIdVerger())).findFirst()
                .orElse(vergers.isEmpty() ? null : vergers.get(0));
        if (v == null) {
            return null;
        }
        p.setLatitude(v.getLatitude());
        p.setLongitude(v.getLongitude());
        p.setSource(SourcePosition.VERGER);
        p.setIdVerger(v.getId());
        p.setNomVerger(v.getNom());
        return p;
    }

    /** Verger le plus proche d'une position (distance sur la sphère, en km). */
    public static Optional<Verger> plusProche(double lat, double lon, List<Verger> vergers) {
        return vergers.stream().min(Comparator.comparingDouble(
                v -> distanceKm(lat, lon, v.getLatitude().doubleValue(), v.getLongitude().doubleValue())));
    }

    public static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * r * Math.asin(Math.sqrt(a));
    }
}
