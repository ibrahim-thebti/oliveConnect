package tn.oliveconnect.api.securite;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.ws.rs.NameBinding;

import tn.oliveconnect.comptes.Profil;

/**
 * ENF5 : ressource réservée aux utilisateurs connectés ; si des profils sont donnés, seulement à ces profils.
 * Contrôlé par FiltreDroits avant toute délégation aux composants métier.
 */
@NameBinding
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface ProfilsAutorises {

    /** Profils admis ; vide = tout utilisateur connecté. */
    Profil[] value() default {};
}
