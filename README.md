# NovaCore — Backend

API REST de la plateforme NovaCore : Java 25, Spring Boot 4.1, PostgreSQL.
Architecture : **monolithe modulaire** vérifié par Spring Modulith (cf. complément technique §23).

## Prérequis

| Outil | Version | Remarque |
|---|---|---|
| JDK | 25 (LTS) | [Eclipse Temurin](https://adoptium.net/) ; définir `JAVA_HOME` |
| Maven | — | inutile : utiliser le wrapper `mvnw` / `mvnw.cmd` fourni |
| Docker Desktop | récent | recommandé : démarre PostgreSQL et Mailpit automatiquement |

## Démarrage rapide

### Option A — avec Docker (recommandé)

```bash
./mvnw spring-boot:run          # Windows : mvnw.cmd spring-boot:run
```

Spring Boot lance `compose.yaml` (PostgreSQL 17 + Mailpit), applique les migrations Flyway puis démarre l'API.

### Option B — PostgreSQL installé localement, sans Docker

```sql
CREATE USER novacore WITH PASSWORD 'novacore';
CREATE DATABASE novacore OWNER novacore;
```

```powershell
$env:DOCKER_COMPOSE_ENABLED="false"
.\mvnw.cmd spring-boot:run
```

Sans Mailpit, les e-mails ne partent pas (l'erreur est journalisée). Utilisez un SMTP de test
ou installez [Mailpit](https://mailpit.axllent.org/) en local (port 1025).

### Adresses utiles (profil dev)

- API : http://localhost:8080/api/v1
- Documentation Swagger : http://localhost:8080/swagger-ui.html
- E-mails capturés (Mailpit) : http://localhost:8025
- Santé : http://localhost:8080/actuator/health

## Structure

```
com.novacore
├── shared/          Socle ouvert : erreurs (ProblemDetail), sécurité JWT, audit, ClientInfo
├── identity/        Comptes, authentification, sessions, mots de passe
│   ├── api/           Contrôleurs + DTO (les entités ne sont jamais exposées)
│   ├── application/   Cas d'usage, règles, émission des jetons
│   └── domain/        Entités JPA + repositories
├── catalog/         Référentiel technologies + domaines (API publique : Catalog)
├── profile/         Profil développeur, compétences, parcours, photo, portfolio, badges, visibilité
├── project/         Projets, candidatures, membres (p.1) + tâches, jalons, Kanban (p.2)
├── qa/              Questions, réponses, solution acceptée, votes, commentaires
├── community/       Communautés : répertoire, adhésion, rôles, publications, invitations
├── search/          Recherche générale et suggestions (fournisseurs dans chaque module)
├── admin/           Tableau de bord, annonces (indicateurs fournis par chaque module)
├── compliance/      Textes légaux, export des données personnelles
├── feed/            Publications, fil, commentaires, réactions, favoris, abonnements, tableau de bord
├── moderation/      Signalements, file de modération, décisions, suspensions (SPI : ReportableContent)
├── messaging/       Messagerie privée : conversations, non-lus, archivage, blocage
└── notification/    Centre de notifications (API publique : Notifier) et e-mails (MailService)
```

Règle Modulith : un module n'utilise que le **package racine** d'un autre module (son API publique).
`ModularityTests` échoue si cette règle est violée.

Les migrations sont dans `src/main/resources/db/migration` (`V<n>__description.sql`).
Hibernate est en `ddl-auto=validate` : **toute modification de schéma passe par une migration Flyway.**

## API d'identité

| Méthode | Route | Accès | Rôle |
|---|---|---|---|
| POST | `/api/v1/auth/register` | public | Inscription (`acceptTerms` et `confirmAge` requis ; 202, e-mail de vérification) |
| POST | `/api/v1/auth/verify-email` | public | Confirmation de l'adresse |
| POST | `/api/v1/auth/verify-email/resend` | public | Renvoi du lien |
| POST | `/api/v1/auth/login` | public | Jeton d'accès (15 min) + refresh token (30 j) |
| POST | `/api/v1/auth/refresh` | public | Rotation des jetons |
| POST | `/api/v1/auth/logout` | public | Révoque la session de l'appareil |
| POST | `/api/v1/auth/password/forgot` | public | Lien de réinitialisation |
| POST | `/api/v1/auth/password/reset` | public | Nouveau mot de passe, révoque toutes les sessions |
| GET | `/api/v1/me` | connecté | Compte courant |
| PUT | `/api/v1/me/password` | connecté | Changement, révoque les autres sessions |
| GET | `/api/v1/me/sessions` | connecté | Appareils connectés |
| DELETE | `/api/v1/me/sessions/{id}` | connecté | Déconnecter un appareil |
| PUT | `/api/v1/me` | connecté | Nom d'affichage |
| PUT | `/api/v1/me/username` | connecté | Nom d'utilisateur (un changement tous les 30 jours) |
| POST | `/api/v1/me/email` | connecté | Nouvelle adresse (mot de passe requis) : lien envoyé à la nouvelle adresse |
| POST | `/api/v1/auth/email-change/confirm` | public | Confirmation par le lien ; l'ancienne adresse est prévenue |
| POST | `/api/v1/me/deactivate` | connecté | Désactivation (mot de passe requis) ; se reconnecter réactive |
| POST | `/api/v1/me/deletion` | connecté | Suppression (mot de passe + `confirmation: "SUPPRIMER"`), effective après 30 jours |
| GET | `/api/v1/admin/users` · `/{id}` | ADMIN | Recherche de comptes (texte, statut, rôle) |
| PUT | `/api/v1/admin/users/{id}/roles` | ADMIN | Rôles globaux (`MODERATOR`, `ADMIN` ; `MEMBER` implicite) |

Erreurs : format RFC 9457 avec un champ `code` stable (`INVALID_CREDENTIALS`, `EMAIL_NOT_VERIFIED`,
`VALIDATION_FAILED` + `errors[]`, etc.).

### Cycle de vie du compte (catalogue §1)

- **Désactivation** : compte et profil masqués, sessions fermées ; la prochaine connexion le réactive.
- **Suppression** : la demande désactive le compte et programme l'anonymisation **30 jours** plus tard ;
  se reconnecter avant annule tout (e-mails à chaque étape). À l'échéance, une tâche planifiée
  remplace l'identité par des valeurs neutres (statut `DELETED`) et publie l'événement `AccountDeleted` :
  le profil (compétences, liens, portfolio) est effacé ; dans les projets, un projet solo est supprimé et la
  responsabilité d'un projet partagé passe au mainteneur (sinon au membre) le plus ancien ; ses tâches sont
  désassignées. Ses questions et réponses publiques restent, signées « Compte supprimé ».
- Le dernier administrateur actif ne peut ni partir ni perdre son rôle ; personne ne retire son propre rôle d'admin.
- Les rôles contextuels du catalogue sont portés par leurs modules : responsable de projet (`project`,
  déjà en place), responsable de communauté et organisation (modules à venir).

## Choix de sécurité (complément §25)

- Mots de passe hachés en BCrypt via `DelegatingPasswordEncoder` (migration vers Argon2 possible sans casse).
- Refresh tokens et jetons d'e-mail : 256 bits aléatoires, **stockés uniquement hachés** (SHA-256).
- Rotation du refresh token à chaque usage ; réutilisation d'un ancien jeton = session révoquée.
- Verrouillage temporaire après 5 échecs ; réponses identiques que l'e-mail existe ou non.
- Jetons à usage unique, invalidés quand un nouveau est émis ; délai anti-spam entre deux envois.
- E-mails envoyés seulement **après commit** de la transaction.
- Journal d'audit (`audit_log`) des opérations sensibles, sans secret.
- Secret JWT obligatoire en variable d'environnement (`NOVACORE_JWT_SECRET`, ≥ 32 octets) ; l'application refuse de démarrer sinon (hors profil dev).
- **Révocation immédiate** : chaque requête authentifiée vérifie que la session du jeton est ouverte et le
  compte actif. Déconnexion, changement de mot de passe, suspension, désactivation ou retrait de rôle
  prennent effet tout de suite (un ajout de rôle, au prochain renouvellement du jeton).
- **Limitation des tentatives abusives** par adresse IP (réponse 429, `Retry-After`, code `RATE_LIMITED`) :
  300 requêtes/min sur l'API, 10 connexions/min, 5 inscriptions/h, 5 envois d'e-mail/h, 30 jetons d'e-mail/h,
  30 renouvellements/min. Réglable sous `novacore.rate-limit` (relevé en dev).

**Limites connues / à faire :**
- Compteurs de débit en mémoire : à déplacer dans Redis avant de lancer plusieurs instances.
- MFA pour les comptes modérateur/administrateur (complément §25).
- Refresh token en cookie `HttpOnly` pour le client web (aujourd'hui dans le corps JSON, adapté au mobile).

### Performances côté serveur (catalogue §17)

L'accessibilité de l'interface relève du frontend ; côté API :

- **compression gzip** des réponses JSON au-delà de 1 Ko ;
- **chargement progressif** : toutes les listes sont paginées, et une page ne dépasse jamais 100 éléments ;
- **requêtes conditionnelles** : les lectures de contenu portent un ETag faible ; avec `If-None-Match`, le
  client reçoit un `304` sans corps. Ces réponses sont en `Cache-Control: private, no-cache` (revalidation
  obligatoire) ; `/me`, l'administration, la modération et l'authentification restent en `no-store`.

## Tests

```bash
./mvnw test
```

- Tests unitaires et `ModularityTests` : aucun prérequis.
- `AuthFlowIntegrationTests` (parcours complet sur PostgreSQL) : nécessite Docker, **ignorés automatiquement sinon**.
- Les diagrammes des modules sont générés dans `target/spring-modulith-docs`.

## Production

Profil `prod` (`SPRING_PROFILES_ACTIVE=prod`) : variables listées dans `.env.example`.
Swagger est désactivé, l'API attend un reverse proxy TLS de confiance (`forward-headers-strategy: native`).

### Sauvegardes et restauration

```bash
scripts/backup-db.sh                      # pg_dump compressé + empreinte SHA-256, rotation 14 jours
scripts/restore-db.sh backups/novacore-<date>.dump   # restaure dans « novacore_restore_test » et contrôle
```

- `backup-db.sh` : dossier `BACKUP_DIR`, conservation `BACKUP_RETENTION_DAYS`, chiffrement facultatif pour une
  clé publique GPG (`BACKUP_GPG_RECIPIENT`, la clé privée reste hors du serveur). À planifier (exemple cron
  dans le script) et à copier vers un stockage **séparé** de la production.
- `restore-db.sh` vérifie l'empreinte, déchiffre si besoin, restaure dans une base jetable et affiche la version
  Flyway et le nombre de comptes. **Tester la restauration régulièrement.** Restaurer sur la base de production
  exige `RESTORE_FORCE=yes`, application arrêtée.

## Référentiel (`catalog`)

Listes curées réutilisées partout (profils, questions, projets, filtres de recherche).

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/v1/catalog/technologies` | public — filtres `?kind=` et `?search=`, paginé |
| GET | `/api/v1/catalog/domains` | public |
| POST/PUT | `/api/v1/admin/catalog/technologies` · `/domains` | ADMIN |
| PUT | `…/{id}/active` | ADMIN — activer/désactiver sans supprimer |

Données de base chargées par `V3__catalog.sql` (12 domaines, 32 technologies). Les autres
modules valident leurs références via l'interface `com.novacore.catalog.Catalog`.

## Profil développeur (`profile`)

Identité professionnelle, compétences déclarées (référentiel `catalog`), domaines, liens et visibilité.

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/v1/me/profile` | connecté — créé à la volée si absent |
| PUT | `/api/v1/me/profile` | connecté — infos principales (bio, localisation, expérience…) |
| PUT | `/api/v1/me/profile/visibility` | connecté — `PUBLIC` / `MEMBERS_ONLY` / `PRIVATE` + localisation |
| PUT | `/api/v1/me/profile/skills` · `/domains` · `/links` | connecté — remplace la liste, références validées via `Catalog` |
| GET | `/api/v1/profiles/{username}` | public — respecte la visibilité (jeton optionnel = spectateur) |

Règles : un profil masqué renvoie 404 à un spectateur non autorisé (ne révèle pas son existence) ;
la localisation est masquable indépendamment ; les compétences et domaines inconnus sont rejetés.

### Photo, parcours, badges, aperçu et export (catalogue §2)

| Méthode | Route | Accès |
|---|---|---|
| PUT/DELETE | `/api/v1/me/profile/avatar` | connecté — photo JPEG ou PNG (multipart `file`, 2 Mo maximum) |
| GET | `/api/v1/profiles/{username}/avatar` | public — mêmes règles de visibilité que le profil |
| PUT | `/api/v1/me/profile/experiences` · `/education` · `/certifications` | connecté — remplace la liste, dans l'ordre fourni |
| GET | `/api/v1/badges` | public — badges communautaires et leurs critères |
| GET | `/api/v1/me/profile/preview?viewer=ANONYMOUS\|MEMBER` | connecté — son profil tel que ce visiteur le voit |
| GET | `/api/v1/me/profile/export` | connecté — profil complet en fichier JSON |
| GET | `/api/v1/profiles/{username}/print` | public — page HTML imprimable (ou enregistrable en PDF par le navigateur) |

- **Quatre natures d'information**, distinguées dans la réponse et sur la page imprimable : compétences
  **déclarées** (`skills`), contributions **vérifiées** par la plateforme (`contributions`), **badges**
  communautaires attribués automatiquement selon des critères publics (`badges`), certifications
  **déclarées** et non vérifiées (`certifications`, `verified: false`, avec l'identifiant et le lien de
  l'organisme pour contrôle).
- **Photo** : type reconnu aux premiers octets (jamais au nom), dimensions contrôlées avant décodage,
  image redessinée et réencodée (métadonnées comme la position GPS supprimées), réduite à 512 px ; PNG si
  transparente, sinon JPEG. Stockée hors de la base via `com.novacore.shared.storage.MediaStorage`
  (disque local `novacore.storage.local-dir`, stockage objet S3 à brancher en production) ; l'ancienne
  photo est effacée après validation de la transaction.
- **Parcours** : expériences (date de début obligatoire, fin absente = poste actuel), formation,
  certifications (expiration calculée) ; pas de date future ; liens limités à http(s).
- **Page imprimable** : tout contenu du membre est échappé, et la page est servie avec une politique de
  sécurité qui interdit tout script.
- La suppression d'un compte efface aussi photo, parcours et certifications.

### Portfolio et contributions CODEV

Le profil (personnel comme public) inclut deux sections : `portfolio`, les réalisations choisies par le
membre, et `contributions`, ses projets CODEV tirés de l'équipe des projets (rôle, tâches terminées).

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/v1/me/profile/portfolio` | connecté — ses réalisations, dans l'ordre d'affichage |
| POST | `/api/v1/me/profile/portfolio` | connecté — 20 réalisations au plus |
| PUT/DELETE | `/api/v1/me/profile/portfolio/{itemId}` | titulaire (404 pour la réalisation d'un autre) |
| PUT | `/api/v1/me/profile/portfolio/order` | titulaire — `itemIds` cite chaque réalisation une fois |

Détails : type `PERSONAL`/`ACADEMIC`/`PROFESSIONAL`/`OPEN_SOURCE`/`HACKATHON` ; 10 technologies du
référentiel au plus ; liens limités à http(s) ; pas de date future, fin postérieure au début, fin absente =
« en cours ». Une réalisation peut être **rattachée à un projet CODEV** dont on est membre (une fois par
portfolio) : elle est alors `verified`, statut recalculé à chaque lecture (perdu si l'on quitte l'équipe).
Les contributions et projets rattachés respectent la visibilité du projet pour le spectateur ; les
brouillons ne sont montrés qu'aux membres. Le module `profile` interroge `project` via l'interface
publique `com.novacore.project.Projects`.

## Projets collaboratifs (`project`, partie 1)

Fiches projet, rôles recherchés, candidatures et équipe. Permissions **contextuelles** (rôle dans le
projet), vérifiées côté serveur à chaque action.

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/v1/projects` | public — découverte, filtres `status`/`domainId`/`technologyId`/`search` |
| GET | `/api/v1/projects/{id}` | public — fiche, visibilité respectée |
| POST | `/api/v1/projects` | connecté — le créateur devient OWNER |
| PUT | `/api/v1/projects/{id}` · `/status` · `/visibility` · `/roles` | OWNER/MAINTAINER |
| GET | `/api/v1/me/projects` | connecté — mes projets |
| POST | `/api/v1/projects/{id}/applications` | connecté — postuler |
| GET | `/api/v1/projects/{id}/applications` | OWNER/MAINTAINER |
| POST | `/api/v1/project-applications/{id}/accept` · `/reject` | OWNER/MAINTAINER — accepter crée le membre |
| POST | `/api/v1/project-applications/{id}/withdraw` | le candidat |
| GET/DELETE | `/api/v1/projects/{id}/members[/{userId}]` | membres / gestion |
| PUT | `/api/v1/projects/{id}/members/{userId}/role` | OWNER |
| POST | `/api/v1/projects/{id}/ownership` | OWNER — transfert de responsabilité |

Règles clés : une candidature ne donne **aucun** accès tant qu'elle n'est pas acceptée ; le OWNER ne
peut pas quitter sans transférer ; ajouts, retraits, changements de rôle et transferts sont audités.

### Tâches, jalons et Kanban (`project`, partie 2)

Espace de travail **réservé aux membres** du projet (l'accès suit l'acceptation d'une candidature).

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/v1/projects/{id}/board` | membre — tableau Kanban (4 colonnes) |
| POST | `/api/v1/projects/{id}/tasks` | membre — créer une tâche |
| PUT | `/api/v1/tasks/{id}` · `/move` · `/dependencies` | membre — éditer, déplacer, lier |
| DELETE | `/api/v1/tasks/{id}` | auteur ou responsable |
| GET/POST | `/api/v1/projects/{id}/milestones` | membre (lire) / responsable (créer) |
| PUT/DELETE | `/api/v1/milestones/{id}` · `/status` | responsable |

Détails : tâches avec statut (TODO/IN_PROGRESS/IN_REVIEW/DONE), priorité, assigné (membre uniquement),
échéance et jalon ; **dépendances avec détection de cycle** ; progression des jalons (tâches terminées).

### Collaboration d'équipe (`project`, catalogue §7)

| Méthode | Route | Accès |
|---|---|---|
| PUT | `/api/v1/projects/{id}/deliverables` | responsable — remplace la liste (affichée sur la fiche publique) |
| POST/GET | `/api/v1/projects/{id}/invitations` | responsable — inviter par nom d'utilisateur / invitations en attente |
| GET | `/api/v1/me/project-invitations` | invité — mes invitations en attente |
| POST | `/api/v1/project-invitations/{id}/accept` · `/decline` | invité (acceptée → contributeur) |
| DELETE | `/api/v1/project-invitations/{id}` | responsable — retirer |
| GET/POST | `/api/v1/projects/{id}/threads` | membre — fils de discussion de l'équipe |
| PUT/DELETE | `/api/v1/project-threads/{id}` | auteur (modifier) ; auteur ou responsable (supprimer) |
| GET/POST | `/api/v1/project-threads/{id}/comments` | membre |
| DELETE | `/api/v1/project-thread-comments/{id}` | auteur ou responsable |
| GET/POST | `/api/v1/projects/{id}/documents` (`?kind=`) | membre — documents de référence (liens) |
| DELETE | `/api/v1/project-documents/{id}` | auteur de l'ajout ou responsable |

Chaque rôle recherché porte une **disponibilité attendue** (`commitment`, ex. « 5 h par semaine »).
Types de document : SPEC, DESIGN, GUIDE, MEETING_NOTES, DECISION, OTHER. Notifications :
PROJECT_INVITATION, PROJECT_INVITATION_ACCEPTED, PROJECT_THREAD_COMMENT. Un compte supprimé perd ses invitations.

## Questions et réponses (`qa`)

Entraide technique : questions contextualisées (code, erreur, résultat attendu, essais), réponses,
solution acceptée, votes, commentaires. Lecture publique, écriture réservée aux membres connectés.

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/v1/questions` | public — filtres `status`/`category`/`technologyId`/`tag`/`unanswered`/`search`, tri `createdAt`/`score`/`lastActivityAt` |
| GET | `/api/v1/questions/categories` | public — catégories et libellés |
| GET | `/api/v1/questions/{id}` · `/similar` | public — page complète (jeton optionnel : votes et droits du lecteur) |
| POST | `/api/v1/questions` | connecté — 1 à 5 technologies du référentiel, 5 mots-clés au plus |
| PUT | `/api/v1/questions/{id}` | auteur |
| POST | `/api/v1/questions/{id}/close` · `/reopen` | auteur ou modérateur (l'auteur ne rouvre pas une fermeture de modération) |
| DELETE | `/api/v1/questions/{id}` | auteur tant qu'il n'y a pas de réponse, ou modérateur |
| POST | `/api/v1/questions/{id}/answers` | connecté — 15 caractères minimum, question non fermée |
| PUT/DELETE | `/api/v1/answers/{id}` | auteur (une solution acceptée n'est supprimable que par un modérateur) |
| POST/DELETE | `/api/v1/answers/{id}/accept` | auteur de la question — une seule solution par question |
| PUT | `/api/v1/questions/{id}/vote` · `/api/v1/answers/{id}/vote` | connecté — `direction` 1, -1 ou 0 (retrait) ; pas de vote pour soi |
| POST | `/api/v1/questions/{id}/comments` · `/api/v1/answers/{id}/comments` | connecté |
| DELETE | `/api/v1/qa-comments/{id}` | auteur ou modérateur |
| GET | `/api/v1/me/questions` · `/api/v1/me/answers` | connecté |
| GET | `/api/v1/users/{username}/questions` · `/answers` | public — historique d'un membre actif |

Détails : **catégorie** de la question (BUG, CONCEPT, DESIGN, BEST_PRACTICE, PERFORMANCE, SECURITY, TOOLING,
OTHER par défaut), distincte des mots-clés libres ; mots-clés normalisés (`#Spring Boot` → `spring-boot`) ; liens de source limités à http(s) ;
compteurs (score, réponses, vues) mis à jour par des UPDATE atomiques, sûrs face aux votes simultanés ;
une vue est comptée à chaque consultation par un autre que l'auteur (sans dédoublonnage pour l'instant) ;
fermetures, réouvertures, suppressions et choix de solution sont audités.

## Fil d'actualité et réseau (`feed`, catalogue §3)

Publications des membres, interactions, abonnements et tableau de bord. Lecture publique (selon la
visibilité de chaque publication), écriture réservée aux membres connectés.

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/v1/feed` | public — `scope` ALL ou FOLLOWING (connecté), filtres `type`/`category`/`technologyId`, `cursor` + `size` |
| POST | `/api/v1/posts` | connecté — brouillon, ou publiée si `publish: true` |
| GET | `/api/v1/posts/{id}` | public — lien direct (`permalink` : `/posts/{id}`) |
| PUT/DELETE | `/api/v1/posts/{id}` · POST `…/publish` | auteur |
| POST | `/api/v1/posts/{id}/share` | connecté — partage interne avec commentaire facultatif |
| PUT/DELETE | `/api/v1/posts/{id}/pin` | auteur — épinglée sur son profil (3 au plus) |
| PUT/DELETE | `/api/v1/posts/{id}/reaction` · `/bookmark` | connecté — une réaction par membre (LIKE, CELEBRATE, INSIGHTFUL, SUPPORT, CURIOUS) ; favoris |
| GET/POST | `/api/v1/posts/{id}/comments` | public / connecté — `parentId` pour répondre (un niveau) |
| PUT/DELETE | `/api/v1/post-comments/{id}` | auteur ; suppression aussi par l'auteur de la publication ou un modérateur |
| POST | `/api/v1/post-images` · GET `/{id}` | connecté (multipart `file`) / selon la visibilité de la publication |
| GET | `/api/v1/me/posts?status=DRAFT` · `/me/bookmarks` · `/me/dashboard` | connecté |
| GET | `/api/v1/users/{username}/posts` · `/network` · `/followers` · `/following` | public |
| PUT/DELETE | `/api/v1/users/{username}/follow` | connecté |

- **Types** déduits du contenu : TEXT, LINK, IMAGE (4 au plus, réencodées en 1600 px), PROJECT (présentation
  d'un projet CODEV dont on est membre, montré seulement aux lecteurs qui peuvent le voir), SHARE. Catégories
  GENERAL, SHOWCASE, RESOURCE, NEWS, CAREER, EVENT ; jusqu'à 5 technologies ; visibilité PUBLIC ou MEMBERS_ONLY.
- **Fil chronologique** chargé par tranches avec un curseur (date de publication + identifiant, sans doublon
  ni saut). Le fil personnalisé par centres d'intérêt reste à étudier (« si utile » dans le catalogue).
- **Aperçu des liens** récupéré par le serveur avec des garde-fous **SSRF** : http(s) sur les ports standard,
  adresses publiques uniquement (réseau interne, boucle locale, métadonnées cloud refusés), redirections
  revérifiées une à une, délais courts, 512 Ko lus au plus, pas d'image distante. Désactivable
  (`novacore.feed.link-preview-enabled`).
- **Partage** : on partage toujours l'original, et un partage n'est jamais plus visible que lui ; si l'original
  disparaît, le partage reste avec `sharedPostUnavailable: true`.
- **Modération** : une publication signalée peut être masquée (réversible ; son auteur la voit encore, ses images
  aussi), un commentaire est supprimé avec ses réponses.
- **Tableau de bord** : publications (publiées, brouillons, réactions et commentaires reçus), réseau, projets en
  cours, activité d'entraide. Communautés (§6) et notifications (§9) s'y ajouteront.
- Quotas par membre et par 24 h (`novacore.feed`) : 50 publications, 300 commentaires, 40 images.
- Compteurs (réactions, commentaires, partages) tenus par UPDATE atomiques ; les publications d'un auteur
  suspendu ou désactivé disparaissent du fil ; la suppression d'un compte efface ses contenus et recalcule
  les compteurs des publications touchées.

## Communautés (`community`, catalogue §6)

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/v1/communities` | public — répertoire : `kind`, `technologyId`, `domainId`, `country`, `parentId`, `search` |
| POST | `/api/v1/communities` | connecté — le créateur devient responsable (10 communautés au plus) |
| GET/PUT/DELETE | `/api/v1/communities/{slug}` | public / responsables / responsable principal |
| POST | `/api/v1/communities/{slug}/join` · `/leave` | connecté |
| GET | `/api/v1/communities/{slug}/members` (`status`) | selon la visibilité ; demandes et exclus pour les responsables |
| POST | `…/members/{userId}/approve` · `/reject` · `/unban` ; PUT `/role` ; DELETE (`ban`) | responsables (rôles : responsable principal) |
| POST | `/api/v1/communities/{slug}/ownership` | responsable principal |
| POST/GET | `/api/v1/communities/{slug}/invitations` ; GET `/me/community-invitations` | responsables (ou membres d'une communauté ouverte) / invité |
| POST/DELETE | `/api/v1/community-invitations/{id}/accept` · `/decline` · DELETE | invité / auteur ou responsable |
| GET/POST | `/api/v1/communities/{slug}/posts` (`kind`) · `/activity` | lecture selon la visibilité / membres |
| PUT/DELETE | `/api/v1/community-posts/{id}` · `/pin` ; GET/POST `/comments` ; PUT/DELETE `/community-comments/{id}` | auteur, responsables |
| GET/POST | `/api/v1/communities/{slug}/reports` · `/{caseId}/resolve` · `/dismiss` | responsables |

- **Types** : thématique (web, mobile, IA, cybersécurité, cloud, DevOps… via les domaines et technologies du
  référentiel), **chapitre local** (pays obligatoire, rattachable à une communauté), **établissement**.
- **Adhésion** ouverte, sur validation (responsables prévenus) ou sur invitation ; visibilité publique ou
  privée (page visible, publications et membres réservés aux membres).
- **Rôles** : responsable (un seul, transmissible), modérateurs (nommés par le responsable), membres ;
  exclusion durable possible. Changements de rôle, exclusions et transferts audités.
- **Publications** : discussions, ressources (lien obligatoire), annonces (responsables, épinglables à 3,
  les membres sont prévenus) ; commentaires ; activité récente (adhésions, publications, commentaires).
- **Signalements** : chaque page affiche ses règles, ses responsables et la procédure de signalement et de
  contestation. Les signalements des publications et commentaires d'une communauté sont traités par ses
  responsables (modération déléguée via `com.novacore.moderation.ModerationDesk` : retrait ou classement,
  jamais de sanction de compte) ; la communauté elle-même relève de l'équipe de modération.
- Suppression d'un compte : publications et commentaires effacés, responsabilité transmise au modérateur
  (sinon au membre) le plus ancien, communauté vide supprimée.

## Notifications et messagerie (`notification`, `messaging`, catalogue §9)

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/v1/me/notifications` (`unreadOnly`) · `/unread-count` | connecté — centre de notifications, historique |
| POST | `/api/v1/me/notifications/{id}/read` · `/read-all` ; DELETE `/{id}` | connecté |
| POST | `/api/v1/conversations` | connecté — écrire à un membre (`recipient` = nom d'utilisateur) |
| GET | `/api/v1/conversations` (`archived`) · `/{id}/messages` (`before`, `size`) | participants |
| POST | `/api/v1/conversations/{id}/messages` · `/read` · `/archive` · `/unarchive` | participants |
| GET | `/api/v1/me/messages/unread-count` · `/me/blocks` | connecté |
| PUT/DELETE | `/api/v1/users/{username}/block` | connecté — plus aucun message dans un sens ni dans l'autre |

- **Notifications** (enregistrées dans la transaction de l'action, jamais pour sa propre action) : réponse,
  commentaire et solution acceptée (Q&R) ; commentaire, réponse à un commentaire et nouvel abonné (fil) ;
  candidature reçue, acceptée ou refusée, tâche confiée, changement de statut (projets) ; **rappels
  d'échéance** (tâche due le jour même ou le lendemain, jalon sous deux jours, un seul rappel par échéance).
  Les notifications lues sont purgées après 180 jours. Les modules appellent `com.novacore.notification.Notifier`.
- **Messagerie** : conversation créée au premier message (une seule par paire de membres), lien ou référence
  de projet (montrée seulement si le lecteur peut voir le projet), non-lus par conversation et au total,
  archivage personnel (une conversation archivée ressort au message suivant). Limites contre les messages
  indésirables : blocage dans les deux sens, 500 messages et 20 nouveaux interlocuteurs par jour, comptes
  inactifs injoignables. Un message signalé est le seul contenu privé montré aux modérateurs ; retiré, il est
  remplacé par une mention dans la conversation.

## Recherche (`search`, catalogue §8)

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/v1/search?q=…&type=…&limit=5` | public — résultats regroupés : PROFILE, PROJECT, QUESTION, COMMUNITY, TECHNOLOGY |
| GET | `/api/v1/search/suggestions?q=…` | public — mots-clés (technologies, étiquettes les plus utilisées) |
| GET | `/api/v1/profiles?skill=…&minLevel=…&availability=…&experienceLevel=…&country=…&mentoring=…&domainId=…&search=…` | public — recherche de profils |

Chaque module participe en implémentant `com.novacore.search.SearchProvider` et applique **ses propres règles
de visibilité** : profils privés jamais listés, profils réservés aux membres seulement pour un visiteur connecté,
comptes suspendus ou désactivés exclus, projets privés ou masqués exclus. Recherche de profils : toutes les
compétences `skill` sont exigées, au niveau `minLevel` ou au-dessus ; le pays ne filtre que les profils dont la
localisation est visible. La découverte de projets par technologie couvre aussi les compétences demandées par les rôles.

## Modération (`moderation`)

Les membres signalent un contenu ; les signalements d'un même contenu sont regroupés dans un **dossier**
traité par un modérateur. Grille de sanctions de la maquette : classement sans suite, retrait du contenu,
avertissement, suspension (jusqu'à 30 jours par un modérateur), bannissement (administrateur seulement).

| Méthode | Route | Accès |
|---|---|---|
| POST | `/api/v1/reports` | connecté — `targetType` QUESTION/ANSWER/QA_COMMENT/PROJECT/PROFILE/POST/POST_COMMENT, motif, précisions |
| GET | `/api/v1/me/reports` | connecté — ses signalements et leur issue (PENDING/ACTION_TAKEN/NO_VIOLATION) |
| GET | `/api/v1/moderation/cases` | MODERATOR/ADMIN — file, filtres `status` (OPEN par défaut, ALL), `targetType`, `escalated` |
| GET | `/api/v1/moderation/cases/{id}` | MODERATOR/ADMIN — contenu figé et actuel, signalements, auteur, antécédents, décision |
| POST | `…/cases/{id}/dismiss` · `/resolve` | MODERATOR/ADMIN — classer, ou décider (`removeContent`, `warnAuthor`, `suspendDays`/`suspendPermanently`, `note` obligatoire) |
| POST | `…/cases/{id}/escalate` · `/restore` | MODERATOR/ADMIN — transmettre à un administrateur ; annuler un masquage |
| GET/POST | `/api/v1/moderation/users/{userId}` · `/suspend` · `/reinstate` | MODERATOR/ADMIN — situation et sanctions directes d'un compte |

Règles clés :
- un signalement par membre et par dossier, pas sur son propre contenu, 20 par jour au plus ; motif
  « autre » avec précisions ; le titre et un extrait du contenu sont figés au premier signalement (preuve) ;
- retrait : questions, réponses et commentaires sont **supprimés** (via les suppressions modérateur de `qa`) ;
  un projet est **masqué** (réversible, l'équipe le voit encore mais ne peut pas le republier) ; un profil ne
  se retire pas, la suspension du compte le masque ;
- un modérateur ne tranche pas un dossier qui le concerne ; un dossier transmis n'est tranché que par un
  administrateur ; personne ne se sanctionne soi-même, un administrateur n'est jamais suspendu, seul un
  administrateur suspend un modérateur, bannit ou lève un bannissement ;
- une suspension ferme toutes les sessions et prévient le titulaire par e-mail (motif, date de fin) ; une
  suspension temporaire se lève d'elle-même à la connexion suivant son échéance ;
- le signaleur ne voit que l'issue, jamais la note du modérateur ; toutes les décisions sont auditées.

Architecture : les modules de contenu implémentent l'interface `com.novacore.moderation.ReportableContent` ;
`moderation` ne dépend d'aucun d'eux, et passe par `com.novacore.identity.AccountModeration` pour les comptes.

## Administration (`admin`, catalogue §18)

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/v1/admin/dashboard?days=7` | ADMIN — alertes et indicateurs par rubrique |
| GET | `/api/v1/admin/audit?actorId=&action=&targetType=&targetId=&from=&to=` | ADMIN — journal d'audit (`action` = préfixe) |
| GET | `/api/v1/admin/audit/actions` | ADMIN — actions présentes dans le journal |
| GET/POST | `/api/v1/admin/announcements` | ADMIN — historique / publier une annonce |
| PUT/DELETE | `/api/v1/admin/announcements/{id}` · POST `/end` | ADMIN — modifier, supprimer, mettre fin |
| GET | `/api/v1/announcements` | public — annonces en cours (bandeau) |

Rubriques du tableau de bord : membres, modération, questions et réponses, projets, communautés, fil,
messagerie, plateforme. Chaque module les fournit via `com.novacore.admin.DashboardContributor` (agrégats
uniquement, aucune donnée personnelle). Alertes : signalements en attente depuis plus de 48 h, dossiers
transmis aux administrateurs, questions sans réponse depuis 7 jours, événements entre modules bloqués.
L'attribution des rôles (`PUT /api/v1/admin/users/{id}/roles`) et le référentiel existaient déjà.

## Confidentialité et conformité (`compliance`, catalogue §21)

| Méthode | Route | Accès |
|---|---|---|
| GET | `/api/v1/legal` · `/api/v1/legal/{slug}` | public — CGU, confidentialité, code de conduite, droits d'auteur (Markdown, versionnés) |
| GET | `/api/v1/me/data-export` | membre — toutes ses données (fichier JSON) |
| GET | `/api/v1/projects/licenses` | public — licences proposées pour un projet |

- **Export** : chaque module fournit sa rubrique via `com.novacore.compliance.PersonalDataContributor` (compte,
  sessions, profil, fil, Q&R, projets, communautés, messages, notifications, signalements effectués). Colonnes
  choisies explicitement : aucun mot de passe ni jeton ; les autres membres n'apparaissent que par leur identifiant.
  Chaque export est tracé dans le journal d'audit.
- **Mineurs** : l'inscription exige `confirmAge: true` (âge minimal `novacore.identity.minimum-age`, 15 ans) ;
  la date de confirmation est conservée avec celle d'acceptation des CGU.
- **Propriété intellectuelle** : motif de signalement `COPYRIGHT` (précisions obligatoires), distinct du plagiat ;
  licence SPDX facultative sur chaque projet (`license`) ; licences des contenus décrites dans `/legal/copyright`.
- Les textes sont dans `src/main/resources/legal/` ; leur version suit `novacore.identity.terms-version`.
  Suppression du compte : §1 ; sauvegarde et restauration : section « Production ».

## Qualité et exploitation (catalogue §22)

- **Intégration continue** : `.github/workflows/ci.yml` (compilation, tests unitaires, architecture des modules,
  tests d'intégration Testcontainers) ; **Dependabot** chaque semaine (Maven, actions GitHub, images Docker).
- **Supervision** : `/actuator/prometheus` (métriques HTTP, JVM, base, erreurs), sondes `/actuator/health/*` ;
  en production, Actuator écoute sur un port interne (`MANAGEMENT_PORT`, 8081).
- **Suivi des erreurs** : identifiant `X-Request-Id` dans chaque réponse et chaque ligne de journal ; une erreur
  inattendue renvoie `INTERNAL_ERROR` avec cet identifiant, est journalisée avec sa trace et comptée
  (`novacore.errors.unexpected`).
- **Documentation** : [`docs/architecture.md`](docs/architecture.md) (modules, points d'extension, conventions)
  et [`docs/operations.md`](docs/operations.md) (déploiement, supervision, sauvegardes, tâches planifiées).

## Prochains modules

Version 1, domaine par domaine dans l'ordre du catalogue : §1 à §4, §6 à §9, §17 (partie serveur), §18, §21 et
§22 terminés : la version 1 côté backend est complète. Le frontend reste à faire.

## Licence

Distribué sous licence **Apache 2.0** — voir [LICENSE](LICENSE) et [NOTICE](NOTICE).
