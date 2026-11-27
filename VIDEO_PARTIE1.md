# Partie 1 — Reproduction des sous-titres fournis

Cette fiche suit la démonstration transcrite. Les mots « Klock », « RALM », « grand type » et « GWT » désignent respectivement **Keycloak**, **realm**, **grant_type** et **JWT**. Les noms de famille et emails mal transcrits sont remplacés par des données fictives.

## 1. Lancer Keycloak et créer le realm

La consigne Classroom demande Keycloak 19 ; la transcription évoque également 23 et 26. Le projet utilise **19.0.3** afin de respecter le devoir. L’admin initial de cette version Docker est défini par `KEYCLOAK_ADMIN` et `KEYCLOAK_ADMIN_PASSWORD`, et non par les variables de bootstrap des versions récentes.

```bash
docker compose up -d keycloak
```

Ouvrir `http://localhost:8080/admin/`, se connecter avec `admin / admin-lab-only`, puis sélectionner **bdcc**. Le JSON importé crée le realm, les rôles et les comptes. Pour pratiquer la création manuelle sans conflit, utiliser un autre nom de realm et remplacer ce nom dans les requêtes Postman.

`start-dev` utilise une base H2 persistée dans le volume Docker. Le cours évoque une base externe pour les environnements déployés. Exemple de lancement PostgreSQL après création préalable de la base et de l’utilisateur, à adapter aux identifiants du serveur :

```bash
bin/kc.sh start-dev --db=postgres --db-url=jdbc:postgresql://localhost:5432/keycloak --db-username=keycloak --db-password='<mot-de-passe-local>'
```

Sous Windows, remplacer `bin/kc.sh` par `bin\kc.bat`. Cet exemple n’installe pas PostgreSQL ; la stack livrée fonctionne avec H2 et ne nécessite pas de serveur externe.

## 2. Créer le client, les rôles et les utilisateurs

Dans Clients, créer `app-test`, protocole OpenID Connect. Dans la première étape de la vidéo, il est **public** (Client authentication désactivé), avec **Direct Access Grants activé** pour tester le mot de passe. Les libellés varient selon la version ; Keycloak 19 peut présenter Access Type = public/confidential.

Dans Realm roles, créer **USER** et **ADMIN**. Créer ensuite :

| Utilisateur | Mot de passe pédagogique | Realm roles |
|---|---|---|
| user1 | 1234 | USER |
| user2 | 1234 | USER, ADMIN |

Dans Credentials, désactiver **Temporary** pour ces comptes de test. Dans Role mapping, affecter les realm roles. Les emails sont fictifs et aucune vérification d’email n’est demandée pour l’exercice Postman.

La configuration importée correspond à la **fin de la démonstration** : `app-test` est déjà confidentiel et autorise Service Accounts. Pour observer d’abord le client public, désactiver temporairement Client authentication pour ce seul client du laboratoire, puis le réactiver à l’étape 6 avant d’exécuter la collection complète. `angular-app` reste toujours public, avec PKCE et sans Direct Access Grants.

## 3. Découvrir les endpoints OIDC

Realm Settings → OpenID Endpoint Configuration, ou GET :

```text
http://localhost:8080/realms/bdcc/.well-known/openid-configuration
```

Lire `issuer`, `authorization_endpoint`, `token_endpoint` et `jwks_uri`. L’endpoint de jetons est :

```text
http://localhost:8080/realms/bdcc/protocol/openid-connect/token
```

Postman : méthode POST, Body → **x-www-form-urlencoded**. Le Content-Type est `application/x-www-form-urlencoded`, pas `application/json`.

## 4. Tester le mot de passe et analyser les JWT

Avec `app-test` encore public :

```text
grant_type=password
client_id=app-test
username=user1
password=1234
```

Avec la configuration finale confidentielle, ajouter `client_secret=app-test-secret-lab-only`.

La réponse contient notamment `access_token`, `expires_in`, `refresh_token`, `refresh_expires_in` et `token_type`. Ce document de réponse JSON n’est pas un ID token. Un ID token est un jeton OIDC distinct, obtenu dans les flux appropriés avec le scope `openid` ; il n’est pas destiné à autoriser les appels aux API.

Analyser header et payload localement dans la console Postman, avec les scripts de la collection. Dans la configuration livrée, l’access token est signé en RS256 et contient `iss`, `sub`, `aud`, `exp`, `iat`, `preferred_username` et `realm_access.roles`. Comparer les rôles de user1 et user2. Vérifier la durée `exp - iat = 300` secondes.

Observer également le refresh token. Dans Keycloak 19, il peut utiliser HS256, selon la configuration des clés ; relever l’algorithme effectivement présent. Son rôle est le renouvellement, et il n’a pas à porter les mêmes claims d’autorisation que l’access token. La clé privée RS256 reste sur Keycloak ; les services récupèrent les clés publiques JWKS. La simple lecture de JWT ne prouve pas sa validité.

## 5. Renouveler les jetons

```text
grant_type=refresh_token
client_id=app-test
client_secret=app-test-secret-lab-only
refresh_token=<dernier jeton reçu>
```

Aucun username/password n’est requis ici. Avec un client public, omettre le secret. Observer le nouvel access token et conserver le dernier refresh token reçu. La livraison active la rotation : un ancien refresh token réutilisé est rejeté.

**Correction de transcription :** 1800 secondes correspondent à **30 minutes**, pas 10. La durée réellement renvoyée dépend de la session restante et des paramètres SSO/client ; elle n’est pas une garantie de durée fixe pour chaque renouvellement.

## 6. Activer Client authentication et Service Accounts

Clients → `app-test` : activer **Client authentication** (ou Access Type = confidential), puis **Service accounts enabled**. Enregistrer. Dans Credentials, copier le secret de ce client. Dans l’import fourni, sa valeur pédagogique est `app-test-secret-lab-only`.

Dans Service Account Roles, donner **USER** au compte machine, puis envoyer :

```text
grant_type=client_credentials
client_id=app-test
client_secret=app-test-secret-lab-only
```

Ce grant représente le compte de service, sans utilisateur humain. Tester son access token sur `/api/products` : 200. `/api/products/admin` reste interdit : 403.

Reprendre ensuite `grant_type=password`, avec user1/1234, mais **sans secret** : le client confidentiel est refusé (`unauthorized_client` avec Keycloak 19.0.3, HTTP 401). Ajouter le secret : l’authentification réussit. Cela reproduit la distinction soulignée dans les sous-titres.

La collection Postman utilise cette configuration finale. Elle commence par la découverte OIDC et inclut le test de secret absent. `postman/requests.http` fournit aussi les requêtes au format HTTP client IntelliJ.

## 7. Modifier les durées des jetons

Realm Settings → Tokens : modifier Access Token Lifespan, par exemple de 5 minutes à 1 minute. Realm Settings → Sessions (ou les paramètres de session dans Tokens selon l’interface) : examiner SSO Session Idle et SSO Session Max.

Obtenir un nouveau jeton après modification, mesurer `exp - iat` et tester son expiration. Tenir compte de la tolérance d’horloge du backend. Modifier la durée n’affecte pas les jetons déjà émis. Le README détaille cette manipulation et le comportement du refresh token.

## 8. Options de connexion présentées dans la vidéo

Realm Settings → Login permet de découvrir User registration, Forgot password, Remember me, Login with email, Email as username et Verify email. Pour cet exercice, observer les options, puis tester celles souhaitées avec des utilisateurs fictifs.

- **Login with email** autorise la connexion avec l’adresse email en plus du nom d’utilisateur.
- **Email as username** utilise l’adresse email comme nom d’utilisateur ; ce n’est pas le même réglage.
- Forgot password et Verify email nécessitent une configuration SMTP fonctionnelle. Aucun SMTP n’est livré, donc ces fonctionnalités ne sont pas annoncées comme opérationnelles.

Themes personnalise les pages d’authentification. User Federation relie notamment LDAP/Active Directory. Identity Providers permet une connexion via un fournisseur externe après configuration de ses identifiants et redirections. Ces possibilités sont expliquées dans le cours ; aucun annuaire ni compte de fournisseur externe n’est nécessaire pour le TP de base.

## 9. Démonstration OTP

Réaliser cette étape avec un **nouvel utilisateur fictif `user-otp`**, afin de garder user1/user2 disponibles pour les tests Postman.

1. Créer `user-otp`, lui attribuer USER et un mot de passe permanent, par exemple `Demo-OTP-2026!` (laboratoire uniquement).
2. Users → user-otp → Required user actions : ajouter **Configure OTP**.
3. Ouvrir dans une fenêtre privée `http://localhost:8080/realms/bdcc/account/` et se connecter avec ce compte.
4. Scanner le QR avec une application compatible TOTP, saisir le code et nommer l’appareil.
5. Fermer la session, se reconnecter et constater la demande du second facteur.
6. Dans Authentication → OTP Policy, relever le nombre de chiffres et la période. La période n’est pas nécessairement 15 secondes ; 30 secondes est courante. Tester avec la valeur réellement configurée.

Le serveur et l’application calculent le code à partir d’un **secret partagé** et du temps. Le QR transporte le secret et les paramètres d’enrôlement ; il ne synchronise pas les horloges en transmettant la date du serveur. Les appareils doivent avoir des horloges suffisamment synchronisées. Après enrôlement, le calcul TOTP ne nécessite pas de communication réseau entre eux. Voir [RFC 6238](https://www.rfc-editor.org/rfc/rfc6238).

Le QR et le secret OTP doivent rester privés. Cette manipulation sur téléphone reste à réaliser par l’étudiant ; aucune capture d’enrôlement ni vérification réelle d’un téléphone n’est simulée dans la livraison. L’OTP par email/SMS n’est pas équivalent à cette configuration TOTP et nécessite d’autres composants.

## 10. Politique de mots de passe

Authentication → Password Policy : examiner Minimum Length, Digits, Uppercase, Lowercase, Special Characters, Not Username et Not Recently Used. Après les tests de base, définir par exemple : longueur minimale 12, au moins un chiffre, une majuscule, une minuscule et un caractère spécial.

Créer un compte fictif supplémentaire et tenter de définir `1234` : le mot de passe doit être refusé. Définir ensuite un mot de passe respectant la politique. Conserver dans le compte rendu la règle et le message observé. La vidéo présente aussi l’expiration et l’historique : noter leurs effets sans imposer automatiquement une durée de 365 jours au projet.

L’import garde les mots de passe `1234` du cours pour reproduire la démonstration. La politique renforcée est une manipulation à effectuer après les scénarios automatisés ; elle n’est pas activée silencieusement sur les comptes d’exercice.

## Preuves à recueillir pour le rendu

Capturer le realm sélectionné, les deux rôles, les affectations user1/user2, les réponses Postman et les statuts 401/403/200. Pour l’OTP et la politique de mots de passe, ajouter uniquement les résultats réellement observés. Masquer les jetons complets, secrets client et secrets OTP. Les résultats déjà vérifiés dans cette livraison sont indiqués dans `VERIFICATION.md`.

Référence complémentaire : [guide d’administration officiel Keycloak](https://www.keycloak.org/docs/latest/server_admin/index.html). Les libellés de cette documentation évoluent ; la version exécutée ici reste 19.0.3.
