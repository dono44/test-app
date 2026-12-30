# DARKO MINER Android

Projet Android ARM64 reconstruit avec compilation automatisée via GitHub Actions.

## Compilation automatique
1. Ouvrir l'onglet **Actions** du dépôt.
2. Sélectionner **Build DARKO MINER APK**.
3. Cliquer sur **Run workflow**.
4. Si toutes les étapes réussissent, télécharger l'artefact **DARKO-MINER-debug-APK**.

Le workflow installe le NDK Android, compile les dépendances natives nécessaires à XMRig (libuv, hwloc et OpenSSL), compile XMRig pour ARM64, puis construit l'APK Android.

Le script de construction utilise la chaîne de compilation publiée par le projet XMRig-for-Android, épinglée sur le commit `9e227e960863057b230b9d6c5c517e4d4b934fba`. Le patch optionnel de donation spécifique à ce projet tiers est volontairement désactivé.

## Paramètres actuellement configurés
- Pool : `rx.unmineable.com:3333`
- Algorithme demandé : RandomX (`rx`)
- Identifiant du worker DOT : configuré dans `MinerService.java`

## Écran et veille
- La version 2.2 utilise `FLAG_KEEP_SCREEN_ON` : l'écran reste allumé tant que DARKO MINER est visible au premier plan.
- Lorsque l'utilisateur quitte l'application ou verrouille volontairement le téléphone, l'écran peut s'éteindre normalement ; le verrou partiel du service maintient le processeur éveillé pendant le minage.
- Android et les réglages du fabricant peuvent limiter l'exécution en arrière-plan ; désactiver l'optimisation batterie pour DARKO MINER si le fabricant interrompt le service.

## État et limites connus
- Le workflow GitHub Actions doit terminer avec succès après chaque modification pour produire l'APK mis à jour. La compilation réussie confirme la construction, pas le fonctionnement réel sur tous les téléphones.
- La version 2.1 affiche dans l'application un tableau de bord : état du moteur, connexion au pool, hashrate lorsque XMRig le publie, compteurs de shares et journal des 120 dernières lignes.
- Les messages XMRig sont aussi enregistrés dans le fichier privé de l'application `darkominer.log`; le bouton **PARTAGER LES LOGS** prépare un rapport partageable.
- Les événements restent consultables après fermeture/réouverture de l'écran. Les statistiques dépendent des messages réellement envoyés par le moteur et par le pool.
- Le service démarre uniquement après action de l'utilisateur et ne redémarre pas après un redémarrage du téléphone.
- RandomX est très exigeant : risque de surchauffe, consommation élevée, vieillissement accéléré de la batterie et rentabilité probablement faible sur téléphone.
- Vérifier auprès d'UnMineable que le port, l'algorithme et le format du worker sont acceptés pour le paiement DOT.
- L'artefact produit est un APK debug, non un APK de publication signé.
- Le minage démarre uniquement après action de l'utilisateur et reste signalé par une notification persistante.

## Build local Windows
Prérequis : Git Bash, Android SDK/NDK 27.1.12297006, CMake, Ninja, Git, Perl, Autoconf, Automake et Libtool.
Définir `ANDROID_HOME`, puis exécuter `build_engine.ps1` dans PowerShell.

## Sources et licences
Voir `THIRD_PARTY_NOTICES.md` pour les composants open source utilisés et leurs licences.
