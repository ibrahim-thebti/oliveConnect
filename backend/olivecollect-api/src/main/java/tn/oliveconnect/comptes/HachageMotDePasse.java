package tn.oliveconnect.comptes;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Hachage des mots de passe (ENF5) : PBKDF2-HMAC-SHA256, sel aléatoire, 600 000 itérations.
 * Format stocké dans Utilisateur.motDePasseHache : {@code pbkdf2-sha256$iterations$sel$empreinte} (Base64).
 * [D] PBKDF2 est fourni par le JDK : aucune bibliothèque supplémentaire.
 */
public final class HachageMotDePasse {

    private static final String ALGO = "PBKDF2WithHmacSHA256";
    private static final String PREFIXE = "pbkdf2-sha256";
    private static final int ITERATIONS = 600_000;
    private static final SecureRandom ALEA = new SecureRandom();

    private HachageMotDePasse() {
    }

    public static String hacher(String motDePasse) {
        byte[] sel = new byte[16];
        ALEA.nextBytes(sel);
        byte[] empreinte = pbkdf2(motDePasse, sel, ITERATIONS);
        Base64.Encoder b64 = Base64.getEncoder();
        return PREFIXE + "$" + ITERATIONS + "$" + b64.encodeToString(sel) + "$" + b64.encodeToString(empreinte);
    }

    /** Opération Utilisateur.verifierMotDePasse (2.3) ; comparaison en temps constant. */
    public static boolean verifier(String motDePasse, String hache) {
        if (motDePasse == null || hache == null) {
            return false;
        }
        String[] p = hache.split("\\$");
        if (p.length != 4 || !PREFIXE.equals(p[0])) {
            return false;
        }
        try {
            Base64.Decoder b64 = Base64.getDecoder();
            byte[] attendu = b64.decode(p[3]);
            byte[] calcule = pbkdf2(motDePasse, b64.decode(p[2]), Integer.parseInt(p[1]));
            return MessageDigest.isEqual(attendu, calcule);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static byte[] pbkdf2(String motDePasse, byte[] sel, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(motDePasse.toCharArray(), sel, iterations, 256);
        try {
            return SecretKeyFactory.getInstance(ALGO).generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException(e);
        } finally {
            spec.clearPassword();
        }
    }

    /** Petit outil : {@code java ... HachageMotDePasse <motDePasse>} affiche l'empreinte à mettre dans un document. */
    public static void main(String[] args) {
        System.out.println(hacher(args[0]));
    }
}
