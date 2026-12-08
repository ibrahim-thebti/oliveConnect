package tn.oliveconnect.donnees;

import java.security.SecureRandom;
import java.util.Locale;

/** Identifiants techniques des documents : préfixe de la classe + horodatage + aléa (ex. « r-lz3k9a-7qf »). */
public final class Identifiants {

    private static final SecureRandom ALEA = new SecureRandom();
    private static final String CHIFFRES = "0123456789abcdefghijklmnopqrstuvwxyz";

    private Identifiants() {
    }

    public static String nouveau(String prefixe) {
        StringBuilder s = new StringBuilder(prefixe).append('-')
                .append(Long.toString(System.currentTimeMillis(), 36)).append('-');
        for (int i = 0; i < 4; i++) {
            s.append(CHIFFRES.charAt(ALEA.nextInt(CHIFFRES.length())));
        }
        return s.toString().toLowerCase(Locale.ROOT);
    }
}
