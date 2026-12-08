package tn.oliveconnect.comptes;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import tn.oliveconnect.donnees.Depot;
import tn.oliveconnect.donnees.Depots;
import tn.oliveconnect.donnees.Identifiants;
import tn.oliveconnect.metier.ErreurMetier;
import tn.oliveconnect.metier.ErreurMetier.Nature;
import tn.oliveconnect.metier.Horloge;

/**
 * Classe de contrôle GestionnaireComptes (2.3), composant « Comptes » (3.2), interface IComptes :
 * UC03 « Demander son inscription », UC21 « Gérer les comptes et les droits », UC24 « S'authentifier ».
 * Les opérations de classe d'Utilisateur et de DemandeInscription (rechercherParLogin, existe, listerComptes,
 * rechercherParStatut) sont réalisées ici sur les dépôts.
 */
@ApplicationScoped
public class GestionnaireComptes {

    /** Messages des maquettes E03, E04, E23 (étape 1.4). */
    static final String IDENTIFIANTS_INCORRECTS = "Identifiant ou mot de passe incorrect";
    static final String COMPTE_NON_ACTIF = "Compte non actif";
    static final String DEJA_EXISTANT = "Un compte ou une demande existe déjà";
    static final String IDENTIFIANT_UTILISE = "Identifiant déjà utilisé";
    static final String MOTIF_OBLIGATOIRE = "Motif obligatoire";

    private static final String EMPREINTE_FACTICE = HachageMotDePasse.hacher("compte-inexistant");
    private static final SecureRandom ALEA = new SecureRandom();

    @Inject
    Depots depots;

    public GestionnaireComptes() {
    }

    public GestionnaireComptes(Depots depots) {
        this.depots = depots;
    }

    private Depot<Utilisateur> utilisateurs() {
        return depots.utilisateurs();
    }

    private Depot<DemandeInscription> inscriptions() {
        return depots.inscriptions();
    }

    // ------------------------------------------------------------------------------------------------ UC24

    /** Utilisateur.rechercherParLogin(identifiant) : l'utilisateur, ou un Agriculteur (sous-classe). */
    public Optional<Utilisateur> rechercherParLogin(String login) {
        return utilisateurs().tous().stream().filter(u -> u.getLogin().equalsIgnoreCase(login)).findFirst();
    }

    /**
     * authentifier(identifiant, motDePasse): Utilisateur — séquence UC24 de l'étape 2.2 :
     * rechercherParLogin, verifierMotDePasse, puis compte actif.
     * Le même message est donné pour un identifiant inconnu et pour un mauvais mot de passe.
     */
    public Utilisateur authentifier(String identifiant, String motDePasse) {
        Utilisateur compte = rechercherParLogin(identifiant).orElse(null);
        // Identifiant inconnu : le calcul est fait quand même, pour ne pas révéler par le temps de réponse
        // qu'un identifiant existe
        String hache = compte != null ? compte.getMotDePasseHache() : EMPREINTE_FACTICE;
        boolean correct = HachageMotDePasse.verifier(motDePasse, hache) && compte != null;
        if (!correct) {
            throw new ErreurMetier(Nature.NON_AUTHENTIFIE, IDENTIFIANTS_INCORRECTS);
        }
        if (!compte.isActif()) {
            throw new ErreurMetier(Nature.INTERDIT, COMPTE_NON_ACTIF);
        }
        return compte;
    }

    // ------------------------------------------------------------------------------------------------ UC03

    /**
     * UC03 : enregistre la demande (statut « En attente », RG03.3).
     * RG03.2 une seule demande ou un seul compte par téléphone et par e-mail ([H] une demande refusée ne
     * bloque pas une nouvelle demande).
     */
    public DemandeInscription demanderInscription(NouvelleInscription saisie) {
        String tel = saisie.getTelephone().trim();
        String email = saisie.getEmail().trim().toLowerCase(Locale.ROOT);
        boolean compteExiste = utilisateurs().existe(u -> tel.equals(u.getTelephone())
                || email.equalsIgnoreCase(u.getEmail()));
        boolean demandeExiste = inscriptions().existe(d -> d.getStatut() != StatutInscription.REFUSEE
                && (tel.equals(d.getTelephone()) || email.equalsIgnoreCase(d.getEmail())));
        if (compteExiste || demandeExiste) {
            throw new ErreurMetier(Nature.CONFLIT, DEJA_EXISTANT);
        }
        DemandeInscription d = new DemandeInscription();
        d.setId(Identifiants.nouveau("i"));
        d.setNom(saisie.getNom().trim());
        d.setPrenom(saisie.getPrenom().trim());
        d.setTelephone(tel);
        d.setEmail(email);
        d.setLocalite(saisie.getLocalite().trim());
        d.setDateDemande(Horloge.maintenant());
        d.setStatut(StatutInscription.EN_ATTENTE);
        return inscriptions().enregistrer(d);
    }

    // ------------------------------------------------------------------------------------------------ UC21

    /** listerComptesEtDemandes(out demandes): comptes (listerComptes) et demandes EN_ATTENTE (rechercherParStatut). */
    public Comptes listerComptesEtDemandes() {
        Comptes c = new Comptes();
        utilisateurs().tous().stream()
                .sorted(Comparator.comparing(Utilisateur::getProfil).thenComparing(Utilisateur::getNom))
                .map(GestionnaireComptes::vue).forEach(c.getCompte()::add);
        c.getDemandeInscription().addAll(inscriptions().filtrer(
                d -> d.getStatut() == StatutInscription.EN_ATTENTE, DemandeInscription::getDateDemande));
        return c;
    }

    /** consulterDemande(idDemande) : informations du demandeur (getInformations). */
    public DemandeInscription consulterDemande(String idDemande) {
        return inscriptions().exiger(idDemande, "Demande d'inscription introuvable");
    }

    /** accepterDemande : Agriculteur.creer(informations, AGRICULTEUR, actif) puis setStatut(ACCEPTEE). */
    public CompteCree accepterDemande(String idDemande) {
        DemandeInscription d = demandeEnAttente(idDemande);
        Agriculteur a = new Agriculteur();
        a.setId(Identifiants.nouveau("u"));
        a.setNom(d.getNom());
        a.setPrenom(d.getPrenom());
        a.setTelephone(d.getTelephone());
        a.setEmail(d.getEmail());
        a.setLocalite(d.getLocalite());
        a.setLogin(loginLibre(d.getPrenom() + "." + d.getNom()));
        a.setProfil(Profil.AGRICULTEUR);
        a.setActif(true);
        String provisoire = motDePasseProvisoire();
        a.setMotDePasseHache(HachageMotDePasse.hacher(provisoire));
        utilisateurs().enregistrer(a);
        d.setStatut(StatutInscription.ACCEPTEE);
        d.setIdCompte(a.getId());
        inscriptions().enregistrer(d);
        return compteCree("Compte créé", a, provisoire);
    }

    /** refuserDemande(idDemande, motif) : RG21.3 motif obligatoire. */
    public void refuserDemande(String idDemande, String motif) {
        if (!Horloge.renseigne(motif)) {
            throw new ErreurMetier(Nature.INVALIDE, MOTIF_OBLIGATOIRE);
        }
        DemandeInscription d = demandeEnAttente(idDemande);
        d.setStatut(StatutInscription.REFUSEE);
        d.setMotifRefus(motif.trim());
        inscriptions().enregistrer(d);
    }

    /** creerCompte(identifiant, nom, profil) : E1 « Identifiant déjà utilisé » (Utilisateur.existe). */
    public CompteCree creerCompte(NouveauCompte saisie) {
        String login = saisie.getIdentifiant().trim();
        if (rechercherParLogin(login).isPresent()) {
            throw new ErreurMetier(Nature.CONFLIT, IDENTIFIANT_UTILISE);
        }
        if (saisie.getProfil() == Profil.AGRICULTEUR) {
            // Un compte agriculteur naît d'une demande d'inscription acceptée (UC03, UC21 nominal)
            throw new ErreurMetier(Nature.INVALIDE,
                    "Un compte agriculteur est créé en acceptant sa demande d'inscription");
        }
        Utilisateur u = new Utilisateur();
        u.setId(Identifiants.nouveau("u"));
        u.setNom(saisie.getNom().trim());
        u.setPrenom(saisie.getPrenom() == null ? null : saisie.getPrenom().trim());
        u.setLogin(login);
        u.setProfil(saisie.getProfil());
        u.setActif(true);
        String provisoire = motDePasseProvisoire();
        u.setMotDePasseHache(HachageMotDePasse.hacher(provisoire));
        utilisateurs().enregistrer(u);
        return compteCree("Compte créé", u, provisoire);
    }

    /** desactiverCompte(idCompte) : setActif(false) — RG21.2 désactivé plutôt que supprimé. */
    public void desactiverCompte(String idCompte, String idAdministrateur) {
        if (idCompte.equals(idAdministrateur)) {
            throw new ErreurMetier(Nature.INVALIDE, "Vous ne pouvez pas désactiver votre propre compte");
        }
        Utilisateur u = utilisateurs().exiger(idCompte, "Compte introuvable");
        u.setActif(false);
        utilisateurs().enregistrer(u);
    }

    /** [D] UC21 A3 (réactivation) : un compte désactivé peut être réactivé. */
    public void reactiverCompte(String idCompte) {
        Utilisateur u = utilisateurs().exiger(idCompte, "Compte introuvable");
        u.setActif(true);
        utilisateurs().enregistrer(u);
    }

    /** UC21 A3 : modifier le profil (RG21.1 exactement un profil). */
    public void modifierProfil(String idCompte, Profil profil, String idAdministrateur) {
        Utilisateur u = utilisateurs().exiger(idCompte, "Compte introuvable");
        if (idCompte.equals(idAdministrateur) && profil != Profil.ADMINISTRATEUR) {
            throw new ErreurMetier(Nature.INVALIDE, "Vous ne pouvez pas retirer votre propre profil administrateur");
        }
        if ((u instanceof Agriculteur) != (profil == Profil.AGRICULTEUR)) {
            // [D] Agriculteur est une sous-classe (vergers, récoltes) : le profil agriculteur ne s'échange pas
            throw new ErreurMetier(Nature.INVALIDE, "Le profil Agriculteur ne peut pas être échangé avec un profil employé");
        }
        u.setProfil(profil);
        utilisateurs().enregistrer(u);
    }

    // ------------------------------------------------------------------------------------------------ outils

    /** Comptes actifs d'un profil (ex. chefs d'équipe désignables, UC11). */
    public List<Utilisateur> comptesActifs(Profil profil) {
        return utilisateurs().filtrer(u -> u.getProfil() == profil && u.isActif(), Utilisateur::getNom);
    }

    public Optional<Utilisateur> compte(String id) {
        return utilisateurs().lire(id);
    }

    public static String nomComplet(Utilisateur u) {
        return u.getPrenom() == null ? u.getNom() : u.getPrenom() + " " + u.getNom();
    }

    /** Compte sans mot de passe haché (vue de l'Administrateur). */
    public static CompteConnecte vue(Utilisateur u) {
        CompteConnecte c = new CompteConnecte();
        c.setId(u.getId());
        c.setNom(u.getNom());
        c.setPrenom(u.getPrenom());
        c.setLogin(u.getLogin());
        c.setProfil(u.getProfil());
        c.setActif(u.isActif());
        c.setTelephone(u.getTelephone());
        c.setEmail(u.getEmail());
        if (u instanceof Agriculteur a) {
            c.setLocalite(a.getLocalite());
        }
        return c;
    }

    private DemandeInscription demandeEnAttente(String idDemande) {
        DemandeInscription d = consulterDemande(idDemande);
        if (d.getStatut() != StatutInscription.EN_ATTENTE) {
            throw new ErreurMetier(Nature.CONFLIT, "Demande déjà traitée");
        }
        return d;
    }

    private static CompteCree compteCree(String message, Utilisateur u, String provisoire) {
        CompteCree c = new CompteCree();
        c.setMessage(message);
        c.setCompte(vue(u));
        c.setMotDePasseProvisoire(provisoire);
        return c;
    }

    /** Identifiant « prenom.nom » sans accent ; suffixe numérique s'il est déjà pris. */
    private String loginLibre(String base) {
        String s = Normalizer.normalize(base, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9.]", "");
        if (s.length() > 30) {
            s = s.substring(0, 30);
        }
        String candidat = s;
        for (int i = 2; rechercherParLogin(candidat).isPresent(); i++) {
            candidat = s + i;
        }
        return candidat;
    }

    /** Mot de passe provisoire de 12 caractères (lettres, chiffres, symbole). */
    private static String motDePasseProvisoire() {
        String lettres = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
        String chiffres = "23456789";
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            s.append(lettres.charAt(ALEA.nextInt(lettres.length())));
        }
        s.append('#');
        for (int i = 0; i < 3; i++) {
            s.append(chiffres.charAt(ALEA.nextInt(chiffres.length())));
        }
        return s.toString();
    }
}
