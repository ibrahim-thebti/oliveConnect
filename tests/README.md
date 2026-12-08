# Tests

| Niveau | Où | Commande |
|---|---|---|
| Validation XSD de **tous** les documents de `xml/documents`, sérialisation JAXB | `backend/olivecollect-xml/src/test` | `backend\mvnw test` |
| Composants métier sur une base en mémoire validée par les XSD : comptes et inscriptions, parcours de collecte complet, capacité de pressoir insuffisante, filtres de la carte | `backend/olivecollect-api/src/test` | `backend\mvnw test` |
| Construction et lecture des documents XML côté client | `frontend/src/**/*.test.js` | `cd frontend; npm test` |
| Essais manuels de l'API REST : connexion (UC24) puis parcours complet, de la déclaration au tableau de bord, et échanges XML | `tests/api.http` | extension REST Client (VS Code) ou IntelliJ, simulateurs démarrés |

Les tests Java lisent les documents directement dans `xml/documents` : un document de démonstration non conforme aux schémas fait échouer la construction.
