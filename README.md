# Angle Presse

Site d’actualité multilingue. Cette copie GitHub est indépendante du site publié.

## Démarrer

- `npm run dev` lance l’aperçu local (Node.js 22 recommandé).
- `npm run build && npm run validate` construit et vérifie le Worker.
- Le code principal est dans `worker/index.js`.

Les fils d’actualité récupèrent des flux RSS publics. Les favoris, le choix de l’assistant et les dossiers importés restent dans le navigateur. Le mode « Approfondir » prépare une consigne et importe le JSON produit par l’assistant choisi ; il n’appelle pas directement une API d’IA.

La connexion de production à ChatGPT Sites n’est pas rattachée à cette copie : il faut une configuration de déploiement distincte si besoin. Aucun secret n’est requis pour l’aperçu local.
