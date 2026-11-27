# Compte rendu — Activité pratique n°5

**Sujet :** sécurité des systèmes distribués avec OAuth 2.0, OpenID Connect et Keycloak.  
**Date de réalisation :** 3 décembre 2026.

## Objectif

Mettre en place un fournisseur d’identité centralisé, observer les jetons délivrés pour plusieurs modes d’authentification et protéger deux microservices Spring Boot consommés par une application Angular.

## Mise en place de Keycloak

Keycloak 19.0.3 est lancé en mode développement dans Docker. Le realm `bdcc` contient deux rôles applicatifs : USER et ADMIN. user1 possède USER ; user2 possède USER et ADMIN. Un administrateur distinct gère le serveur depuis le realm master.

Deux clients séparent les usages : `angular-app` est public et utilise le code d’autorisation avec PKCE ; `app-test` permet les grants password, refresh et Client Credentials de la vidéo et devient confidentiel dans la configuration finale. Le compte de service porte le rôle USER. Un mapper ajoute l’audience `microservices` aux access tokens.

## Authentification et observation des jetons

Avec Postman, une requête de mot de passe retourne un access token et un refresh token. Le premier permet l’accès aux ressources ; le second permet d’obtenir de nouveaux jetons sans ressaisir le mot de passe, tant que la session reste valide. La collection fournie extrait les jetons et décode leurs claims localement.

Le champ `iss` identifie le realm émetteur ; `sub` identifie le sujet ; `aud` précise les destinataires ; `iat` et `exp` délimitent la durée de validité. Les rôles du realm apparaissent dans `realm_access.roles`. La signature est vérifiée par l’API avec les clés publiques JWKS de Keycloak. Le simple décodage du payload n’apporte aucune garantie d’authenticité.

Le renouvellement utilise `grant_type=refresh_token`. La rotation étant activée avec zéro réutilisation, le client doit conserver le dernier refresh token reçu. Client Credentials délivre un access token lié au compte de service, auquel le rôle USER est attribué ; il ne représente pas user1 ou user2.

Les valeurs initiales sont : access token de 300 secondes, session SSO inactive limitée à 1800 secondes et durée maximale SSO de 36000 secondes. Le README décrit l’expérience de réduction des durées de vie, à reproduire dans la console Keycloak.

## Architecture sécurisée

Le navigateur charge Angular depuis Nginx sur le port 4200. Angular redirige l’utilisateur vers Keycloak sur le port 8080. Après authentification, l’adaptateur échange le code avec PKCE, puis l’intercepteur HTTP transmet l’access token aux API.

Nginx route `/api/products` vers Product Service, port 8081, et `/api/customers` vers Customer Service, port 8082. Les services valident chacun la signature, l’issuer, l’audience et la validité temporelle du JWT. Une configuration Spring commune convertit les realm roles en autorités ROLE_USER et ROLE_ADMIN.

Les lectures sont accessibles à USER et ADMIN. Les endpoints `/admin` exigent ADMIN. Un appel sans jeton retourne 401 ; un utilisateur authentifié disposant de droits insuffisants reçoit 403. Le contrôle est effectué dans les services et reste effectif même si l’on appelle les API directement.

## Reproduire la démonstration

1. Exécuter `docker compose up -d --build` depuis le dossier du projet.
2. Exécuter `python3 scripts/smoke.py` pour les scénarios automatisés.
3. Ouvrir l’application sur `http://localhost:4200` et utiliser user1 pour constater la lecture autorisée et l’accès ADMIN refusé.
4. Se déconnecter, utiliser user2 et constater l’accès ADMIN autorisé.
5. Importer la collection Postman et exécuter les douze requêtes dans l’ordre.
6. Comparer les claims Access/Refresh dans la console Postman, puis réaliser l’expérience de durée de vie décrite dans le README.

Les identifiants du laboratoire et les instructions détaillées figurent dans `README.md`. Les résultats de vérification de cette livraison sont consignés dans `VERIFICATION.md`.

## Limites

Les données métier sont fictives et en lecture seule. HTTP, le mode développement et les secrets de démonstration limitent l’usage à un laboratoire local. La version 19 de Keycloak est volontairement conservée pour correspondre au sujet.

Ce travail suit les consignes de Classroom et les sous-titres de la première vidéo fournis par l’utilisateur. Le guide `VIDEO_PARTIE1.md` reprend les manipulations supplémentaires et explique les corrections techniques de transcription. Les sous-titres des deux vidéos Spring/Angular n’ont pas été fournis ; cette partie est une implémentation des consignes écrites. Le projet n’a pas été remis dans Classroom.

## Compléments de la vidéo

Le guide associé détaille les options de connexion, les thèmes, la fédération LDAP et les fournisseurs d’identité. Il propose une manipulation OTP sur un compte fictif distinct et une politique de mots de passe renforcée, sans perturber les comptes utilisés par Postman. Ces opérations manuelles sont distinguées des tests réellement exécutés dans le bilan de vérification.

![Accès administrateur vérifié avec user2](captures/user2-200.jpg)
