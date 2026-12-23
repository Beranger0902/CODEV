# Exploitation du backend NovaCore

## Déploiement

Profil `prod` (`SPRING_PROFILES_ACTIVE=prod`), derrière un reverse proxy qui termine TLS. Variables requises :

| Variable | Rôle |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | connexion PostgreSQL |
| `NOVACORE_JWT_SECRET` | secret de signature des jetons (32 caractères au moins) |
| `NOVACORE_FRONTEND_URL`, `NOVACORE_CORS_ORIGINS` | liens des e-mails, origines autorisées |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD` | envoi des e-mails |
| `MANAGEMENT_PORT` | port interne d'Actuator (8081 par défaut, facultatif) |

Les migrations Flyway s'appliquent au démarrage. Swagger est désactivé en production.

## Supervision

| Point d'accès | Port | Usage |
|---|---|---|
| `/actuator/health/liveness`, `/actuator/health/readiness` | interne (8081) | sondes de l'orchestrateur |
| `/actuator/prometheus` | interne (8081) | métriques pour Prometheus |
| `/api/v1/admin/dashboard` | public, ADMIN | indicateurs métier et alertes |

Le port d'Actuator ne doit **pas** être publié par le reverse proxy.

Métriques utiles (Prometheus) :

- `http_server_requests_seconds` : latence et volume par route et statut ;
- `novacore_errors_unexpected_total` : erreurs 500, par type d'exception (à alerter dès qu'elle augmente) ;
- `hikaricp_connections_*`, `jvm_*` : base de données et JVM.

Exemple de règle d'alerte :

```yaml
- alert: NovaCoreErreursInattendues
  expr: increase(novacore_errors_unexpected_total[10m]) > 0
  labels: { severity: warning }
```

## Suivi des erreurs

Chaque requête reçoit un identifiant (`X-Request-Id`, repris du client s'il est valide), présent dans chaque
ligne de journal et dans le corps des erreurs 500 (`requestId`). Pour un incident signalé par un membre :
retrouver l'identifiant, puis la trace complète dans les journaux.

## Sauvegardes et restauration

Scripts dans `scripts/` (voir aussi la section « Production » du README) :

- `backup-db.sh` : sauvegarde compressée (`pg_dump -Fc`), à planifier chaque jour ; conserver les copies hors
  du serveur, chiffrées ;
- `backup-db.sh` vérifie l’empreinte SHA-256 et applique la rotation (14 jours par défaut) ;
- `restore-db.sh` : restaure dans une base de contrôle séparée (`novacore_restore_test`) et vérifie le
  résultat ; à exécuter régulièrement pour s’assurer que les sauvegardes sont exploitables.

## Intégration continue

`.github/workflows/ci.yml` : à chaque push sur `main` ou `beranger` et sur chaque pull request, compilation,
tests unitaires, vérification de l'architecture et tests d'intégration sur PostgreSQL (Testcontainers).
Dependabot (`.github/dependabot.yml`) propose chaque semaine les mises à jour de Maven, des actions GitHub et
des images Docker.

## Tâches planifiées

| Tâche | Fréquence | Effet |
|---|---|---|
| Purge des comptes supprimés | `novacore.identity.deletion-purge-interval` | anonymisation au terme du délai de grâce |
| Rappels d'échéance | `novacore.project.reminders-interval` | notifications TASK_DUE et MILESTONE_DUE |
| Purge des notifications lues | quotidienne | suppression après 180 jours |
