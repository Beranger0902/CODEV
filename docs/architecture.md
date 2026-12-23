# Architecture du backend NovaCore

## Vue d'ensemble

Monolithe modulaire Spring Boot 4 (Java 25), une base PostgreSQL 17, migrations Flyway. Les modules sont des
paquets de `com.novacore` vérifiés par Spring Modulith (`ModularityTests`) : un module n'utilise que l'API
publique des autres (paquet racine du module), jamais leurs classes internes, et aucune dépendance circulaire
n'est tolérée. Les diagrammes générés sont dans `target/spring-modulith-docs` (et en artefact de la CI).

| Module | Rôle |
|---|---|
| `shared` | socle ouvert : sécurité JWT, erreurs, audit, stockage, filtres web (débit, ETag, identifiant de requête) |
| `identity` | comptes, sessions, rôles, cycle de vie (désactivation, suppression), administration des comptes, journal d'audit |
| `catalog` | référentiel des technologies et domaines |
| `profile` | profil développeur, parcours, portfolio, badges, recherche de profils |
| `project` | projets collaboratifs : équipe, candidatures, invitations, Kanban, jalons, discussion, documents |
| `qa` | questions, réponses, commentaires, votes |
| `feed` | fil d'actualité, abonnements, réactions |
| `community` | communautés : adhésion, rôles, publications, modération déléguée |
| `notification` | centre de notifications, e-mails |
| `messaging` | messagerie privée, blocages |
| `moderation` | signalements, dossiers, décisions, suspensions |
| `search` | recherche générale et suggestions |
| `admin` | tableau de bord, annonces |
| `compliance` | textes légaux, export des données personnelles |

Chaque module suit la même découpe : `domain` (entités, dépôts), `application` (services, règles, vues),
`api` (contrôleurs REST, DTO).

## Points d'extension (SPI)

Quand un module transverse a besoin d'information venant des autres, il publie une interface que les modules
implémentent. Le module transverse ne dépend ainsi d'aucun d'eux.

| Interface | Module | Implémentée par | Usage |
|---|---|---|---|
| `moderation.ReportableContent` | moderation | qa, feed, project, profile, community, messaging | rendre un contenu signalable, le masquer, le restaurer |
| `search.SearchProvider` | search | profile, project, qa, community, catalog | résultats de la recherche générale, suggestions |
| `admin.DashboardContributor` | admin | identity, moderation, qa, project, community, feed, messaging | indicateurs et alertes du tableau de bord |
| `compliance.PersonalDataContributor` | compliance | identity, profile, feed, qa, project, community, messaging, notification, moderation | export des données d'un membre |

Chaque implémentation applique **ses propres règles de visibilité** : un contenu privé ou masqué n'apparaît
jamais à quelqu'un qui n'y a pas droit, quel que soit le point d'entrée.

## Événements entre modules

Les effets différés passent par des événements Spring Modulith persistés (`event_publication`) : un événement
non traité est rejoué au redémarrage, et le tableau de bord signale ceux qui restent bloqués.
Exemple : `identity.AccountDeleted` déclenche le nettoyage dans profile, project, feed, community,
messaging, notification.

## Conventions

- **Erreurs** : Problem Details (RFC 9457) avec un `code` stable (`ApiException`) ; une erreur inattendue renvoie
  `INTERNAL_ERROR` et l'identifiant de requête.
- **Sécurité** : JWT HS256 de courte durée, sessions révocables immédiatement, limitation de débit par adresse IP.
- **Compteurs** (réactions, commentaires, membres) : mis à jour par des `UPDATE` atomiques en SQL natif.
- **Schéma** : géré exclusivement par Flyway (`ddl-auto=validate`) ; une migration publiée ne se modifie jamais.
- **Pagination** : toutes les listes sont paginées, 100 éléments au plus par page.
- **Audit** : toute opération sensible passe par `AuditLogger`, dans la transaction de l'appelant.

## Tests

- Tests unitaires des règles métier (`*RulesTest`, entités) : rapides, sans base.
- `ModularityTests` : architecture des modules.
- Tests d'intégration (`@SpringBootTest` + Testcontainers) : lancés en CI, ignorés sans Docker.
- Scénarios de bout en bout par domaine, contre l'API lancée en local.
