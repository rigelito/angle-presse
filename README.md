# Angle Presse

Site d’actualité multilingue. Cette copie GitHub est indépendante du site publié.

## Démarrer

- `npm run dev` lance l’aperçu local (Node.js 22 recommandé).
- `npm run build && npm run validate` construit et vérifie le Worker.
- Le code principal est dans `worker/index.js`.

Les fils d’actualité récupèrent des flux RSS publics. Les favoris, le choix de l’assistant et les dossiers importés restent dans le navigateur. Le mode « Approfondir » prépare une consigne et importe le JSON produit par l’assistant choisi ; il n’appelle pas directement une API d’IA.

La connexion de production à ChatGPT Sites n’est pas rattachée à cette copie : il faut une configuration de déploiement distincte si besoin. Aucun secret n’est requis pour l’aperçu local.


### Choisir un modèle API dans l’application Android

Dans **Mon IA → Rester 100 % dans Angle**, choisissez OpenAI ou Gemini. **Obtenir une clé API** ouvre la page officielle de gestion des clés du fournisseur. Saisissez votre propre clé et cochez l’accord, puis **Afficher mes modèles**. Cette action interroge le catalogue avec votre clé, sans lancer d’article. La liste présente les modèles reconnus pour la recherche web qui figurent dans la réponse de votre projet. Vous pouvez aussi saisir l’identifiant API exact d’un modèle compatible qui n’apparaît pas encore dans la liste.

Une fois la clé enregistrée, choisissez un autre modèle et appuyez sur **Enregistrer le modèle** : Angle garde la clé et le consentement existants. Un modèle non disponible n’est jamais remplacé par un autre sans votre choix. Les modes sans clé et les configurations des autres fournisseurs restent disponibles.
