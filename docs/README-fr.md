# Step Access

**Step Access** est une expérimentation Android hors ligne destinée à l’accessibilité. Elle génère un nombre de pas configurable et peut écrire des enregistrements clairement identifiés dans Health Connect.

L’application n’injecte aucun événement dans le capteur matériel de pas d’Android. Elle écrit uniquement des enregistrements générés par l’application dans Health Connect, après autorisation de l’utilisateur.

## Fonctionnalités

- Kotlin, Jetpack Compose et Material 3.
- Générateur Kotlin pur avec horloge monotone injectable.
- Préréglages de 60, 90 et 110 pas/minute ; plage personnalisée de 10 à 200.
- Démarrer, arrêter, réinitialiser et suivre la durée active.
- Écriture Health Connect avec identifiants de client pour éviter les doublons.
- Service de santé au premier plan avec action Arrêter.
- Interface en anglais, français et arabe avec prise en charge RTL.
- Fonctionnement hors ligne, sans compte et sans permission INTERNET.

## Limites importantes

Les valeurs générées ne sont pas des événements du capteur matériel et ne modifient pas le compteur de pas système Android. Les enregistrements Health Connect sont marqués comme saisies manuelles. L’autorisation ACTIVITY_RECOGNITION sert uniquement de prérequis Android au service au premier plan ; l’application ne l’utilise pas pour lire les pas du capteur.

Les applications tierces peuvent ignorer ces enregistrements si elles lisent directement les capteurs ou appliquent leurs propres contrôles. L’utilisation de données générées pour obtenir des récompenses, des avantages d’assurance ou des résultats de compétition peut enfreindre les règles du service concerné. La compatibilité tierce n’a pas été vérifiée.

## Compilation

Prérequis : JDK 17, Android SDK 37.1 (compilation) ; cible API 36 et Gradle 9.6.0.

```sh
gradle test assembleDebug
```

L’APK debug est généré dans `app/build/outputs/apk/debug/app-debug.apk`.

## Documentation

- [Fonctionnement](how-it-works.md)
- [Autorisations](permissions.md)
- [Matrice de compatibilité](compatibility.md)

Licence : GPL-3.0-or-later.
