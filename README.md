# NovaPlay — lecteur IPTV pour Android TV

Lecteur IPTV (codes Xtream ou lien M3U) pour Google TV / Android TV / box Android.

## Compilation

Chaque envoi sur la branche `main` lance GitHub Actions, qui compile l'APK et le publie dans **Releases** (`NovaPlay.apk`).

Installation sur la télé :

```
adb connect <IP_DE_LA_TELE>
adb install -r NovaPlay.apk
```

L'APK est toujours signé avec la même clé (`app/novaplay.jks`), donc une nouvelle version s'installe par-dessus l'ancienne sans perdre les réglages.

## Télécommande dans le lecteur

| Touche | Direct | Films / séries |
|---|---|---|
| Haut / Bas | Chaîne précédente / suivante | Haut : infos · Bas : menu |
| OK | Liste des chaînes | Pause / lecture |
| Gauche | Revenir à la dernière chaîne | Reculer (10 s, plus si maintenu) |
| Droite | Menu du lecteur | Avancer (10 s, plus si maintenu) |
| 0 à 9 | Aller au numéro de chaîne | — |
| Menu | Menu du lecteur | Menu du lecteur |
| Retour | Quitter | Masquer les infos, puis quitter |
