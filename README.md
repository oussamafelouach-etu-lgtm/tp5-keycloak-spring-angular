<div align="center">

# TP5 · Sécurité des systèmes distribués

### OAuth 2.0 · OpenID Connect · Keycloak · Spring Boot · Angular

Une application complète pour comprendre l’authentification centralisée, les JWT et les autorisations par rôles dans une architecture de microservices.

![Keycloak 19.0.3](https://img.shields.io/badge/Keycloak-19.0.3-4D4D4D?logo=keycloak&logoColor=white)
![Spring Boot 3.5.8](https://img.shields.io/badge/Spring_Boot-3.5.8-6DB33F?logo=springboot&logoColor=white)
![Angular 19.2](https://img.shields.io/badge/Angular-19.2-DD0031?logo=angular&logoColor=white)
![Docker Compose](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)

[Démarrage](#démarrer) · [Architecture](#architecture) · [Guide de la vidéo](VIDEO_PARTIE1.md) · [Compte rendu](COMPTE_RENDU.md) · [Vérifications](VERIFICATION.md)

</div>

## Le projet en une minute

Ce TP met en place **deux API Spring Boot**, une interface **Angular** et un serveur d’identité **Keycloak**. Un utilisateur se connecte une seule fois, consulte les produits et les clients, puis teste une action réservée au rôle ADMIN. Les services contrôlent eux-mêmes les jetons et les rôles.

La première partie reprend les sous-titres fournis de la vidéo : realm **bdcc**, client **app-test**, utilisateurs **user1 / user2**, grants password, refresh et client credentials. La seconde applique les consignes écrites du devoir à une application Spring Boot + Angular. Le détail des manipulations OTP et de politique de mots de passe est dans le [guide vidéo](VIDEO_PARTIE1.md).

> **Laboratoire local.** Keycloak 19 correspond à la version demandée dans le sujet. HTTP, `start-dev`, mots de passe et secrets visibles dans ce dépôt sont des valeurs de démonstration. Utiliser ce projet uniquement en local ; il ne constitue pas une configuration de production.

## Aperçu

Captures prises le 27 décembre 2026 sur l’application lancée avec Docker Compose.

**1. Connexion centralisée sur Keycloak, realm bdcc.**

![Page de connexion Keycloak du realm bdcc](captures/connexion-keycloak.jpg)

**2. user1 (USER) : lecture des deux services, HTTP 200.**

![Interface Angular avec user1 : produits et clients chargés](captures/user1-donnees-200.jpg)

**3. user1 (USER) : accès ADMIN refusé, HTTP 403.**

![Interface Angular : accès administrateur refusé pour user1](captures/user1-403.jpg)

**4. user2 (USER, ADMIN) : accès ADMIN autorisé, HTTP 200.**

![Interface Angular avec user2 et accès administrateur autorisé](captures/user2-200.jpg)

## Sommaire

- [Démarrer](#démarrer)
- [Architecture et technologies](#architecture)
- [Comprendre le parcours de connexion](#comprendre-le-parcours-de-connexion)
- [Explorer le dépôt](#explorer-le-dépôt)
- [Partie 1 : manipulations Keycloak](#partie-1--manipulations-keycloak)
- [Partie 2 : sécurisation Spring et Angular](#partie-2--sécurisation-spring-et-angular)
- [Vérifier et développer](#vérifier-et-développer)
- [Arrêt et dépannage](#arrêt-et-dépannage)
- [Périmètre et sources](#périmètre-et-sources)

## Démarrer

### 1. Prérequis

- Docker avec le plugin **Docker Compose v2 ou ultérieur** et BuildKit (utilisé pour le cache Maven).
- Ports **4200**, **8080**, **8081** et **8082** disponibles.
- Une connexion Internet pour le premier téléchargement des images et dépendances.
- **Python 3**, uniquement pour le test de bout en bout ; Java, Maven et Node ne sont pas nécessaires pour démarrer avec Docker.

### 2. Cloner et lancer

```bash
git clone https://github.com/AyoubElho/tp5-keycloak-spring-angular.git
cd tp5-keycloak-spring-angular
```

Le dépôt étant privé, utiliser un compte GitHub autorisé lors du clonage. Puis lancer :

```bash
docker compose up -d --build
python3 scripts/smoke.py
```

Le premier démarrage télécharge les images et dépendances ; il peut prendre plusieurs minutes. Les conteneurs démarrés ne sont pas nécessairement déjà prêts : le test Python attend leur disponibilité jusqu’à 180 secondes après son lancement. Patienter jusqu’à ce que Keycloak ait importé `bdcc`. Ouvrir [l’application Angular](http://localhost:4200) avec **localhost**, et non l’adresse IP. La première visite redirige vers Keycloak.

### 3. Se connecter

| Compte | Mot de passe de laboratoire | Rôles |
|---|---|---|
| user1 | 1234 | USER |
| user2 | 1234 | USER, ADMIN |
| admin (realm master, console seulement) | admin-lab-only | Administration Keycloak |

L’administrateur de l’application est **user2**. Le compte **admin** sert à gérer Keycloak et n’est pas un compte utilisateur de l’interface Angular.

| Accès local | Adresse | Usage |
|---|---|---|
| Application Angular | [localhost:4200](http://localhost:4200) | Connexion, produits, clients, test ADMIN |
| Console Keycloak | [localhost:8080/admin/](http://localhost:8080/admin/) | Sélectionner le realm `bdcc` après connexion admin |
| Product Service | `http://localhost:8081/api/products` | Appel API direct avec Bearer JWT |
| Customer Service | `http://localhost:8082/api/customers` | Appel API direct avec Bearer JWT |

### 4. Faire la démonstration

1. Se connecter comme user1 et charger les données : les deux services répondent 200.
2. Tester ADMIN : réponse 403.
3. Se déconnecter et se reconnecter comme user2 : l’action ADMIN répond 200.
4. Importer `postman/TP5.postman_collection.json` dans Postman et exécuter les douze requêtes dans l’ordre. Aucune variable d’environnement supplémentaire n’est nécessaire.

## Architecture

```mermaid
flowchart LR
  U[Navigateur] --> A[Angular / Nginx :4200]
  U -->|Code + PKCE| K[Keycloak 19 :8080]
  A -->|Bearer JWT /api/products| P[Product Service :8081]
  A -->|Bearer JWT /api/customers| C[Customer Service :8082]
  P -. Clés publiques JWKS .-> K
  C -. Clés publiques JWKS .-> K
```

Nginx route les appels vers deux processus Spring Boot distincts. Les API protègent leurs endpoints elles-mêmes : retirer le bouton Angular ne constitue jamais une protection. Les données sont fictives, en mémoire et en lecture seule.

| Élément | Choix |
|---|---|
| Serveur d’identité | Keycloak 19.0.3, version demandée par le sujet |
| API | Spring Boot 3.5.8, Java 17 minimum (images Java 21) |
| Interface | Angular 19.2, keycloak-js 19.0.3 |
| Client navigateur | `angular-app`, public, Authorization Code + PKCE S256 |
| Client Postman et machine | `app-test`, confidentiel, Direct Access Grants + Service Accounts, rôle USER pour le compte de service |
| Audience attendue | `microservices` |

## Comprendre le parcours de connexion

```mermaid
sequenceDiagram
  actor U as Utilisateur
  participant A as Angular
  participant K as Keycloak
  participant S as API Spring Boot
  U->>A: Ouvrir localhost:4200
  A->>K: Authorization Code + challenge PKCE S256
  K->>U: Formulaire de connexion
  U->>K: Identifiants du compte
  K-->>A: Code d’autorisation
  A->>K: Code + vérificateur PKCE
  K-->>A: Jetons OIDC / OAuth2
  A->>S: GET /api/... + Bearer access token
  S->>K: Charger les clés publiques JWKS (avec cache)
  S->>S: Vérifier signature, issuer, audience, dates et rôle
  S-->>A: 200, 401 ou 403
```

**Authentification** : Keycloak détermine qui se connecte. **Autorisation** : chaque API décide si les rôles du sujet permettent l’action demandée. L’interface propose volontairement le bouton ADMIN à user1 pour constater le refus du backend.

Les jetons restent en mémoire dans le navigateur. Avant les appels, l’adaptateur renouvelle l’access token si sa durée restante est trop courte. Le client Angular est public : son code ne contient aucun client secret.

## Explorer le dépôt

```text
tp5-keycloak-spring-angular/
├── compose.yaml                 # Keycloak + 2 API + Angular/Nginx
├── Dockerfile.backend           # Construction Java commune aux 2 API
├── pom.xml                      # Projet Maven multi-modules
├── security-common/             # Validation JWT et conversion des rôles + tests
├── product-service/             # Produits et endpoint ADMIN
├── customer-service/            # Clients et endpoint ADMIN
├── frontend/                    # Angular, adaptateur Keycloak, proxy Nginx
├── keycloak/bdcc-realm.json      # Realm prêt à importer
├── postman/
│   ├── TP5.postman_collection.json
│   └── requests.http            # Variante IntelliJ HTTP Client
├── scripts/smoke.py             # Vérification réelle de la stack
├── captures/                    # Captures réelles USER / ADMIN
├── VIDEO_PARTIE1.md             # Manipulations suivant les sous-titres
├── COMPTE_RENDU.md              # Explication du travail réalisé
└── VERIFICATION.md              # Résultats observés et limites
```

| Document | Quand le lire |
|---|---|
| [Guide de la vidéo](VIDEO_PARTIE1.md) | Refaire les manipulations de console, client public → confidentiel, OTP et politique de mots de passe |
| [Compte rendu](COMPTE_RENDU.md) | Comprendre les objectifs, la démarche et le résultat |
| [Bilan des vérifications](VERIFICATION.md) | Distinguer les tests exécutés des manipulations restant manuelles |
| [Collection Postman](postman/TP5.postman_collection.json) | Exécuter les douze requêtes dans l’ordre |
| [Requêtes IntelliJ](postman/requests.http) | Reproduire les appels dans HTTP Client |

## Partie 1 — Manipulations Keycloak

L’import JSON préconfigure les éléments ci-dessous. Pour refaire manuellement la manipulation, démarrer Keycloak seul (`docker compose up -d keycloak`), créer un autre realm de travail et suivre ces étapes. Conserver `bdcc` pour exécuter le projet tel quel.

1. **Téléchargement et lancement** : Compose télécharge `quay.io/keycloak/keycloak:19.0.3`, puis exécute `start-dev --import-realm`. Alternative sans Docker : télécharger l’archive officielle 19.0.3, la décompresser, utiliser un JDK compatible avec cette version, puis lancer `bin/kc.sh start-dev --import-realm` après avoir placé le JSON dans `data/import`. Sous Windows : `bin\kc.bat`. Le projet ne dépend pas de cette alternative.
2. **Administrateur** : les variables `KEYCLOAK_ADMIN` et `KEYCLOAK_ADMIN_PASSWORD` créent le compte initial lors du premier démarrage. L’admin de `master` est distinct des utilisateurs applicatifs.
3. **Realm** : créer `bdcc`, qui isole utilisateurs, clients, rôles et sessions.
4. **Clients** : créer les deux clients OIDC indiqués dans le tableau. Pour Angular : accès public, Standard Flow activé, Direct Access Grants désactivé, redirections `http://localhost:4200/*`, Web Origins `http://localhost:4200`, PKCE S256. Le client public ne possède aucun secret.
5. **Utilisateurs** : créer user1 et user2 ; définir leurs mots de passe avec Temporary désactivé. Ne pas laisser d’action obligatoire en attente pour les tests du grant password.
6. **Rôles** : créer les realm roles `USER` et `ADMIN`.
7. **Affectations** : user1 → USER ; user2 → USER et ADMIN. Dans Service Account Roles de `app-test`, affecter USER.
8. **Audience** : dans chaque client, ajouter un mapper de type Audience, Included Custom Audience = `microservices`, Add to access token activé. Ce mapper est présent dans l’export.
9. **Tokens** : Realm Settings → Tokens → Access Token Lifespan = 5 minutes ; Realm Settings → Sessions → SSO Session Idle = 30 minutes et SSO Session Max = 10 heures. Revoke Refresh Token activé, Max Reuse = 0. Selon l’interface Keycloak 19, certains paramètres de session figurent dans l’onglet Tokens.

### Postman et endpoint de jetons

Toutes les requêtes POST utilisent `application/x-www-form-urlencoded` :

```text
http://localhost:8080/realms/bdcc/protocol/openid-connect/token
```

| Test | Champs du formulaire |
|---|---|
| Mot de passe | `grant_type=password`, `client_id=app-test`, `client_secret=app-test-secret-lab-only`, `username=user1`, `password=1234` |
| Refresh | `grant_type=refresh_token`, même client ID et secret, `refresh_token=<dernier refresh_token reçu>` |
| Client credentials | `grant_type=client_credentials`, `client_id=app-test`, `client_secret=app-test-secret-lab-only` |

Le grant password sert uniquement à reproduire l’exercice Postman. Angular utilise le code d’autorisation avec PKCE. Client Credentials authentifie une application au nom de son compte de service, sans utilisateur humain, et ne fournit normalement pas de refresh token.

La collection remplace les variables `access_token` et `refresh_token` à chaque renouvellement et conserve séparément `service_token`. Pour l’analyse, ouvrir la console Postman : les scripts décodent localement les claims des deux JWT. Ne pas copier des jetons réels dans un décodeur public ni dans un compte rendu.

### Premier appel avec curl

Sans authentification, cet appel doit répondre **401** :

```bash
curl -i http://localhost:4200/api/products
```

Demander un jeton pour user1 avec le client confidentiel de démonstration :

```bash
curl --request POST \
  http://localhost:8080/realms/bdcc/protocol/openid-connect/token \
  --data-urlencode 'grant_type=password' \
  --data-urlencode 'client_id=app-test' \
  --data-urlencode 'client_secret=app-test-secret-lab-only' \
  --data-urlencode 'username=user1' \
  --data-urlencode 'password=1234'
```

Copier uniquement la valeur `access_token` de la réponse, puis remplacer le texte indiqué :

```bash
curl -i http://localhost:4200/api/products \
  --header 'Authorization: Bearer REMPLACER_PAR_ACCESS_TOKEN'
```

Résultat attendu : **200** avec les deux produits. Réutiliser le même jeton sur `/api/products/admin` donne **403**. Obtenir un jeton pour user2 permet l’accès ADMIN.

### Analyse des deux JWT

Un JWT contient `header.payload.signature`, en Base64URL pour les deux premières parties. Décoder le payload n’est pas vérifier la signature.

| Champ | Interprétation |
|---|---|
| `alg`, `kid` (header) | Algorithme de signature et identifiant de clé publique |
| `iss` | Émetteur : `http://localhost:8080/realms/bdcc` |
| `sub` | Identifiant du sujet |
| `aud` | Destinataire(s) ; l’access token doit viser `microservices` |
| `azp` | Client ayant demandé le jeton |
| `iat`, `exp` | Date d’émission et expiration en secondes Unix |
| `realm_access.roles` | Rôles utilisés par les API |
| `scope` | Scopes accordés |
| `typ`, `session_state`, `jti` | Type, session et identifiant du jeton selon le jeton émis |

L’access token autorise l’accès à l’API. Le refresh token est destiné à l’endpoint de jetons : ses claims peuvent différer et il ne doit pas être envoyé comme Bearer à l’API. Sa validité dépend des sessions SSO et client ; elle n’est pas définie par Access Token Lifespan.

**Expérience de durée de vie :** réduire Access Token Lifespan à 60 secondes, obtenir un nouveau jeton, vérifier `exp - iat`, attendre l’expiration puis appeler l’API avec l’ancien access token : 401 après la tolérance d’horloge Spring (par défaut environ 60 secondes). Renouveler avec le refresh token valide : nouvel access token accepté. Réutiliser l’ancien refresh token après rotation : `invalid_grant`. Si la session SSO est expirée, une nouvelle connexion est nécessaire. Rétablir les valeurs initiales après l’expérience. Modifier la durée de vie n’allonge ni ne raccourcit les jetons déjà émis.

## Partie 2 — Sécurisation Spring et Angular

`security-common` contient la configuration partagée. Chaque API vérifie la signature via JWKS, l’émetteur, l’expiration et l’audience. Les realm roles sont convertis en autorités Spring `ROLE_USER` et `ROLE_ADMIN`. Une authentification valide sans rôle autorisé donne 403 ; un jeton absent ou invalide donne 401.

| Endpoint | USER | ADMIN | Sans token |
|---|---|---|---|
| GET `/api/products` | 200 | 200 | 401 |
| GET `/api/customers` | 200 | 200 | 401 |
| GET `/api/products/admin` | 403 | 200 | 401 |
| GET `/api/customers/admin` | 403 | 200 | 401 |

L’issuer public reste `localhost:8080`, y compris à l’intérieur des conteneurs. L’adresse JWKS interne utilise `keycloak:8080`. Cette distinction permet de vérifier correctement `iss` sans demander à un conteneur de contacter son propre localhost.

Angular initialise l’adaptateur avant l’application, demande PKCE S256, garde les jetons en mémoire et renouvelle l’access token avant les appels. L’intercepteur ajoute le Bearer uniquement aux chemins locaux `/api/`. La déconnexion ferme la session Keycloak. Nginx fournit le même origin pour Angular et les API, sans CORS permissif.

## Vérifier et développer

### Résultats réellement obtenus

| Vérification | Résultat |
|---|---|
| Tests Spring | **4 tests**, aucun échec |
| Collection Postman exécutée avec Newman | **12 requêtes, 17 assertions**, aucun échec |
| Build Angular de production | Réussi |
| Images Docker applicatives | Construites et démarrées |
| Test Python sur la stack réelle | Signature altérée et audience incorrecte refusées ; rôles, refresh et compte de service vérifiés |
| Navigateur | user1 : lecture 200 / ADMIN 403 ; user2 : ADMIN 200 |

Ces résultats décrivent la vérification locale du **3 décembre 2026**. Les badges de technologies ne représentent pas une exécution de CI. Le [bilan détaillé](VERIFICATION.md) précise les manipulations non exécutées, dont l’enrôlement OTP sur téléphone et l’expérience d’attente d’expiration.

### Exécuter les contrôles

Avec la stack Docker déjà démarrée, depuis la racine du dépôt :

```bash
python3 scripts/smoke.py
```

Pour la collection Postman, importer le fichier et lancer Collection Runner, ou utiliser Newman sans ajouter de dépendance au projet :

```bash
npm exec --yes --package=newman -- newman run postman/TP5.postman_collection.json
```

Node et npm sont nécessaires uniquement pour cette variante Newman. La collection utilise ses propres variables et remplace les jetons à chaque authentification. Conserver l’ordre initial des requêtes pour les tests USER puis ADMIN.

### Développer hors Docker


```bash
# Tests Spring (Java 17+ et Maven 3.9+)
mvn test

# Frontend (Node 22 et npm)
cd frontend
npm ci
npm run build
# Développement avec le proxy vers les API sur l’hôte
npm start
```

Le démarrage complet avec Compose est la voie recommandée. Pour lancer les API hors Docker, démarrer Keycloak avec Compose, exécuter `mvn package`, puis ouvrir deux terminaux pour `java -jar product-service/target/product-service-1.0.0.jar` et `java -jar customer-service/target/customer-service-1.0.0.jar`. Ne pas lancer simultanément Nginx et `npm start` sur le port 4200.

Tests fournis : règles d’autorisation et conversion des rôles sous Spring ; `scripts/smoke.py` vérifie les API avec de vrais JWT, leur signature, leur audience, la rotation refresh, les identités USER/ADMIN et le compte machine. Le script ne remplace pas le test interactif du navigateur.

## Arrêt et dépannage

```bash
docker compose ps
docker compose logs --tail=80 keycloak product-service customer-service
docker compose down
```

L’arrêt conserve le volume Keycloak. L’import au démarrage ignore un realm déjà existant : modifier le JSON ne met pas à jour ce realm. Faire les modifications dans la console ou importer sous un nouveau nom en adaptant la configuration. Ne supprimer le volume que si l’on souhaite volontairement perdre utilisateurs et réglages du laboratoire.

- `invalid_grant` : mot de passe incorrect, action obligatoire en attente, refresh token expiré/réutilisé ou session fermée.
- `invalid_client` / `unauthorized_client` : secret absent ou incorrect, mauvais type de client ou grant non autorisé.
- 401 dans une API : vérifier le Bearer, `iss`, `exp` et `aud`, puis l’accès aux JWKS.
- 403 : vérifier l’affectation des realm roles puis obtenir un nouveau jeton.
- `redirect_uri` refusée : utiliser exactement `http://localhost:4200/`.
- 502 depuis Nginx : attendre les API ou consulter leurs logs.

## Périmètre et sources

Version pédagogique locale : HTTP, `start-dev`, comptes et secrets de démonstration connus. Les ports publiés sont limités à 127.0.0.1. Keycloak 19 est conservé pour respecter le sujet ; ce projet n’est pas une configuration de production. Pas de base métier, de découverte de services ou de CRUD, qui ne sont pas demandés dans les consignes écrites.

Les sous-titres fournis par l’utilisateur servent de référence pour la première vidéo. Les noms `bdcc`, `app-test`, `user1`, `user2` et le mot de passe pédagogique `1234` reprennent cette démonstration. Le fichier `VIDEO_PARTIE1.md` détaille le passage public → confidentiel, les compléments OTP et les corrections de transcription. Les deux vidéos Spring/Angular ne sont pas incluses dans cette transcription : la partie 2 implémente les consignes écrites.

- [Spring Security : validation JWT et audience](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
- [Keycloak : adaptateur JavaScript, client public et PKCE](https://www.keycloak.org/securing-apps/javascript-adapter)
- [Keycloak : import de realm](https://www.keycloak.org/server/importExport)
- Vidéos du sujet : [Partie 1](https://www.youtube.com/watch?v=GkdfhMiok3c), [Partie 2a](https://www.youtube.com/watch?v=33B_nQgQaSs), [Partie 2b](https://www.youtube.com/watch?v=YQRYMKbfJTA).

Les documentations en ligne sont évolutives ; le realm fourni et les tests concernent les versions épinglées dans ce projet.

---

Réalisé par [AyoubElho](https://github.com/AyoubElho) dans le cadre de l’activité pratique n°5 sur la sécurité des systèmes distribués.
