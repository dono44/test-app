# DARKO MINER Android

Projet Android ARM64 reconstruit avec compilation automatisée via GitHub Actions.

## Contenu
- Application Android Java avec commandes Démarrer / Arrêter.
- Service Android de premier plan et notification persistante.
- Script de compilation du moteur XMRig pour Android ARM64.
- Workflow GitHub Actions pour produire un APK debug.

## Compilation automatique
1. Ouvrir l'onglet **Actions** du dépôt.
2. Sélectionner **Build DARKO MINER APK**.
3. Cliquer sur **Run workflow**.
4. Si toutes les étapes réussissent, télécharger l'artefact **DARKO-MINER-debug-APK**.

Le workflow compile d'abord XMRig pour Android ARM64 avec le NDK puis l'intègre dans le dossier jniLibs de l'application avant de construire l'APK.

## Paramètres actuellement configurés
- Pool : `rx.unmineable.com:3333`
- Algorithme demandé : RandomX (`rx`)
- Worker / identifiant DOT : configuré dans `MinerService.java`

## État et limites connus
- Le workflow tente de compiler XMRig amont pour Android/NDK. Sa compatibilité doit être confirmée par l'exécution réelle du workflow. En cas d'échec, consulter les journaux Actions ; aucun APK ne sera alors disponible.
- La version actuelle consigne la sortie du moteur dans Logcat sous le tag `DARKO_MINER`. Elle n'affiche pas encore le hashrate dans l'interface.
- Le service démarre uniquement après action de l'utilisateur et ne redémarre pas après un redémarrage du téléphone.
- RandomX est très exigeant : risque de surchauffe, consommation élevée, vieillissement accéléré de la batterie et rentabilité probablement faible sur téléphone.
- Vérifier auprès d'UnMineable que le port, l'algorithme et le format du worker sont acceptés pour le paiement DOT.
- L'artefact produit est un APK debug, non un APK de publication signé.
- Le minage doit rester explicitement déclenché par l'utilisateur et visible via la notification persistante.

## Prérequis pour un build local
Android Studio récent, JDK 17, Android SDK API 35, Android NDK, CMake, Ninja et Git.
