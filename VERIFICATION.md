# Vérifications — 3 décembre 2026

| Vérification exécutée | Résultat |
|---|---|
| `mvn -B test` après adaptation des noms | 4 tests, 0 échec, 0 erreur |
| Compilation Angular de production | Réussite ; avertissements CommonJS de l’adaptateur Keycloak 19 |
| Construction Docker des 3 images applicatives | Réussite |
| Import Keycloak 19.0.3 du realm bdcc | Réussite |
| `python3 scripts/smoke.py` | Réussite avec de vrais jetons |
| Collection Postman exécutée avec Newman | 12 requêtes, 17 assertions, 0 échec |
| Navigateur : connexion user1 puis lecture des deux services | HTTP 200 |
| Navigateur : endpoint ADMIN avec user1 | HTTP 403 |
| Navigateur : déconnexion puis connexion user2, lecture et ADMIN | HTTP 200 |

Le test Python couvre les deux API, les réponses 401/403/200, la signature altérée, le refus d’une audience incorrecte, les grants password/refresh/client_credentials, la rotation du refresh token, le mot de passe incorrect et le client confidentiel sans secret.

La collection Postman valide aussi la découverte OIDC et les claims d’émetteur, audience et expiration. Le refus sans secret renvoie `unauthorized_client` sur la version Keycloak exécutée ; l’assertion reprend ce résultat observé.

## Captures réelles du navigateur

user1 lit les données mais ne possède pas ADMIN :

![Accès ADMIN refusé à user1](captures/user1-403.jpg)

user2 possède ADMIN et accède à l’action :

![Accès ADMIN autorisé à user2](captures/user2-200.jpg)

## Non exécuté

L’enrôlement OTP avec un téléphone, l’application de la politique renforcée, le passage manuel public → confidentiel, la connexion à PostgreSQL/LDAP/fournisseurs externes et l’expérience d’attente d’expiration restent des manipulations décrites dans le guide vidéo. Aucun résultat de ces manipulations n’est présenté comme observé. Les requêtes IntelliJ sont fournies ; la collection équivalente a été exécutée avec Newman.

Les sous-titres des deux vidéos Spring/Angular ne sont pas disponibles : la partie 2 suit les consignes écrites de Classroom. Aucun envoi ni marquage de devoir terminé n’a été effectué dans Classroom.

L’application locale et les conteneurs restent démarrés. Pour les arrêter sans supprimer les données : `docker compose down` depuis le dossier du projet.
