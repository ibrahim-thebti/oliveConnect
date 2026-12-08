# Base de données : BaseX

OliveConnect stocke ses données dans une base XML native, **BaseX**, sur le « Serveur de données » du diagramme de déploiement (étape 3.1).
La base s'appelle `olivecollect`. Elle contient une collection (un dossier) par type d'objet ; chaque objet y est un document XML valide selon `xml/schemas`.

| Collection | Documents | Schéma |
|---|---|---|
| `utilisateurs/` | `<utilisateur>` ou `<agriculteur>`, un fichier par compte (`<id>.xml`) | `comptes.xsd` |

## Installation (poste de développement)

1. Installer **BaseX 13** : <https://basex.org/download/>. Prendre l'archive ZIP et ajouter son dossier `bin` au `PATH`.
2. Choisir un mot de passe pour l'utilisateur `admin` de BaseX :
   ```powershell
   basex -c "ALTER PASSWORD admin <mot de passe>"
   ```
3. Créer la base et charger les données de démonstration, depuis ce dossier :
   ```powershell
   basex initialiser.bxs
   ```
4. Démarrer le serveur HTTP de BaseX sur le port 8984. Son API REST écoute alors sur <http://localhost:8984/rest> :
   ```powershell
   basexhttp -h8984
   ```
   Le port 8984 évite le 8080, souvent occupé (Oracle XE, Tomcat).

Le backend lit le mot de passe dans la variable d'environnement `OLIVECONNECT_BASEX_MOT_DE_PASSE`. Il n'est jamais écrit dans le dépôt.

| Variable | Valeur par défaut |
|---|---|
| `OLIVECONNECT_BASEX_URL` | `http://localhost:8984/rest` |
| `OLIVECONNECT_BASEX_BASE` | `olivecollect` |
| `OLIVECONNECT_BASEX_UTILISATEUR` | `admin` |
| `OLIVECONNECT_BASEX_MOT_DE_PASSE` | *(obligatoire)* |

## Comptes de démonstration

Ces comptes servent **uniquement au développement**. Leurs documents se trouvent dans `xml/documents/comptes/` ; les mots de passe y sont hachés (PBKDF2).

| Identifiant | Mot de passe | Profil | Remarque |
|---|---|---|---|
| `admin` | `Admin#2026` | ADMINISTRATEUR | |
| `agri01` | `Agri#2026` | AGRICULTEUR | |
| `collecte` | `Collecte#2026` | RESPONSABLE_COLLECTE | |
| `collecte02` | `SiLpTHts#859` | RESPONSABLE_COLLECTE | |

| `inactif` | `Inactif#2026` | AGRICULTEUR | compte désactivé : « Compte non actif » |
| `agri02` | `Agri02#2026` | AGRICULTEUR | deux vergers (Sidi Mansour, Agareb) |
| `chef` | `Chef#2026` | CHEF_EQUIPE | |
| `logistique` | `Logistique#2026` | RESPONSABLE_LOGISTIQUE | |
| `pressoir` | `Pressoir#2026` | RESPONSABLE_PRESSOIR | |

Pour calculer l'empreinte d'un nouveau mot de passe, une fois le backend compilé :

```powershell
java -cp backend/olivecollect-api/target/classes tn.oliveconnect.comptes.HachageMotDePasse "MotDePasse"
```
