# Architecture d'implémentation

L'implémentation suit les étapes de conception du modèle Enterprise Architect (`docs/ea/OliveConnect.eapx`) :
- 3.1, le diagramme de déploiement ;
- 3.2, le diagramme de composants.

## Technologies

| Couche | Choix | Justification |
|---|---|---|
| Interface web et intranet | **React 19** compilé par **Vite** en HTML5 / CSS3 / JavaScript | Partie 3 §1 ; un seul savoir-faire pour les deux applications |
| Services REST | **Jakarta REST** (JAX-RS) sur **Open Liberty** (Jakarta EE 10), Java 21 | Backend Java ; services REST qui échangent des documents XML |
| Liaison classes ↔ XML | **JAXB** : classes générées par `xjc` depuis `xml/schemas` | Les schémas XSD restent la référence (cohérence UML ↔ XML) |
| Validation | `javax.xml.validation` : tout document reçu ou enregistré est validé | Partie 3 §2.3 |
| Base de données | **BaseX 13** (base XML native, XQuery, API REST) | Les documents validés sont stockés tels quels (Partie 3 §2.6) |
| Sécurité (ENF5) | Session HTTP (cookie HttpOnly, SameSite=Strict), mots de passe PBKDF2, droits par profil vérifiés à chaque requête, HTTPS | |

## Organisation du dépôt et correspondance avec le modèle

| Dossier | Contenu | Artefact (3.1) | Composants (3.2) |
|---|---|---|---|
| `frontend/` | `index.html` et `src/` | `olivecollect-web` | Application web (6 espaces) |
| `frontend/` | `intranet.html` et `src/intranet/` | `olivecollect-intranet` | Application intranet de saisie |
| `backend/olivecollect-api/` | `tn.oliveconnect.api` | `olivecollect-api.war` | Services REST (`IApiRest`) |
| `backend/olivecollect-api/` | `tn.oliveconnect.comptes`, … (un paquetage par paquetage d'analyse) | `olivecollect-api.war` | Comptes, Vergers, Alertes, Collectes… |
| `backend/olivecollect-api/` | `tn.oliveconnect.donnees` | `olivecollect-api.war` | Accès aux données XML (`IEntrepotXML`) |
| `backend/olivecollect-xml/` | `tn.oliveconnect.xml` | `olivecollect-xml.jar` | Échanges XML : `SerialiseurXML`, `ValidateurXSD` |
| `xml/schemas/` | un XSD par paquetage, plus le catalogue `oliveconnect.xsd` | `schemas-olivecollect.xsd` | |
| `xml/documents/` | données de démonstration et exemples de documents | | |
| `backend/olivecollect-simulateurs/` | `tn.oliveconnect.simulateurs` (jar autonome, port 9090) | — (hors système, [D] ci-dessous) | Systèmes externes simulés : `IFluxMeteo`, `IFluxPressoir` |
| `database/` | création de la base BaseX | `base olivecollect` | Base XML olivecollect |
| `tests/` | essais manuels de l'API, guide des tests | | |

### Règles du code

- **Noms :** une classe Java porte le nom de sa classe d'analyse (2.3). Une méthode porte le nom de l'opération qu'elle réalise.
- **Entités :** les entités sont générées depuis le XSD, dans le paquetage de leur composant. Leurs opérations de recherche sont portées par un dépôt générique `Depot<T>` (une collection BaseX par classe persistante, un document par objet), regroupé dans `Depots`.
- **Erreurs :** les composants métier lèvent `ErreurMetier`, avec le message de la maquette (1.4). Les Services REST la traduisent en code HTTP et en document `<erreur>`.
- **Accès à BaseX :** les composants métier ne connaissent pas BaseX ; ils passent par `EntrepotXML`. Les requêtes XQuery reçoivent les saisies par des variables externes, jamais par concaténation.

## Décisions et hypothèses de l'implémentation

[D] = décision, [H] = hypothèse, à reporter dans le modèle EA si elles sont retenues.

| Repère | Énoncé | Justification |
|---|---|---|
| [D] | Les systèmes externes (service météo / capteurs, système du pressoir) sont simulés par un jar Java SE autonome (`olivecollect-simulateurs`, port 9090), et non par un war déployé dans Liberty. | Ils sont hors du système (3.1) ; un processus séparé rend visibles les pannes (UC19 E1) et les documents invalides (UC26 E1) sans toucher au serveur d'application. |
| [D] | Un document reçu (saisie ou système externe) qui ne respecte pas son XSD est refusé en 400 « Saisie invalide », avec les erreurs XSD (ligne, colonne, message) en détails. | Partie 3 §2.3 : tout document est validé ; les messages de champ des maquettes restent vérifiés en amont par l'interface. |
| [D] | Les systèmes externes appellent `POST /api/echanges/documents` sans session, authentifiés par l'en-tête `X-Cle-Systeme` (`OLIVECONNECT_CLE_SYSTEMES`). | Ce ne sont pas des utilisateurs (ENF5) ; une clé partagée suffit en réseau de démonstration. |
| [D] | L'application intranet (`/intranet`) n'est servie qu'aux adresses du réseau local (boucle locale, privées, lien local), sauf `OLIVECONNECT_INTRANET_OUVERT=true`. | 3.1 : l'intranet est déployé sur le réseau local de la coopérative. |
| [D] | Un seul écran « Notifications », partagé par tous les espaces, avec un compteur de non lues dans le menu. | La consultation des notifications est commune à tous les profils. |
| [D] | Le Responsable de pressoir choisit son pressoir dans l'écran (mémorisé par le navigateur). | Le compte utilisateur (2.3) ne porte pas de pressoir. |
| [D] | L'import périodique (UC23) est vérifié chaque minute, la fréquence (UC22) étant relue à chaque cycle ; un cycle importe aussi les bordereaux en attente (UC19 E1). « Lancer l'import » sans source déclenche un cycle complet dont le rapport ne porte que sur les documents de ce cycle. | La fréquence est modifiable sans redémarrage. |
| [D] | Les dates des notifications sont écrites jj/mm/aaaa. | Même format que les écrans (1.4). |
| [H] | Le chef d'équipe ne peut démarrer une tournée qu'après la validation des affectations par la logistique (« Ressources non encore affectées par la logistique »). | Dans la 2.2, l'affectation des ressources précède le pilotage de la tournée sur le terrain. |
| [H] | Une réception n'est acceptée que pour une benne d'une tournée démarrée ou terminée (« Benne non attendue pour cette tournée »). | Même règle que la liste des bennes attendues (UC19 étape 2). |
| [H] | Le poids reçu au pressoir est réparti entre les vergers d'une benne au prorata des quantités récoltées (tableau de bord). | La réception porte sur une benne, le rendement sur un verger. |
| [H] | Classes de qualité de démonstration : EXTRA, CLASSE_1, CLASSE_2 (paramétrables, UC22). | Non précisées par les exigences. |

## Incréments

| Incrément | Cas | État |
|---|---|---|
| 1. Socle technique | UC24 S'authentifier (E04) | fait |
| 2. Tous les cas | UC01 à UC28, écrans E01 à E25 et application intranet | fait : parcours vérifiés de bout en bout (API, simulateurs, navigateur) |
