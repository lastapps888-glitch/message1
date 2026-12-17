# Lastappsmessage : application SMS / MMS pour Android

Application SMS native (Kotlin, Jetpack Compose, Room, WorkManager). Elle n'a **aucune permission INTERNET** : tout passe par le réseau de l'opérateur.

## Fonctions

| Fonction | Fonctionnement |
|---|---|
| SMS | Envoi et réception via la radio de l'opérateur, sans Internet. Les longs messages sont découpés automatiquement. |
| MMS | Photos (compressées à ~280 Ko) et messages vocaux. Il faut les **données mobiles** de l'opérateur, mais pas de Wi-Fi ni d'Internet. |
| Message vocal | Appui long sur le micro, relâcher pour envoyer. Format AMR (~1,5 Ko/s, 60 s max). |
| Répondre | Glisser une bulle vers la droite, ou appui long puis « Répondre ». |
| Réagir | Appui long sur une bulle : 👍 ❤️ 😂 😮 😢 🙏. Toucher la même réaction la retire. |
| Hors-ligne | Un message est d'abord enregistré en local (statut « En attente de réseau »), puis envoyé dès que le signal revient. |
| Notifications | Réponse rapide depuis la notification. |
| Historique | Les SMS existants sont importés au premier lancement. |

## Réponses et réactions : comment ça passe sur un SMS

Le SMS n'a ni réponse ni réaction natives. Lastappsmessage les encode dans le texte :

```
↩ «début du message cité»
ma réponse

A réagi par 👍 à «début du message»
```

- Entre deux téléphones avec Lastappsmessage, c'est décodé : citation au-dessus de la bulle, emoji sur la bulle.
- Avec une autre appli, le destinataire voit le texte tel quel, lisible comme sur les « tapbacks » de secours.
- Le menu ⋮ permet de garder les réactions **locales** (sans SMS envoyé).

## Dessins et position

Bouton de pièce jointe → **Photo**, **Dessin** ou **Position**.

- **Dessin** : on trace au doigt (8 couleurs dont blanc pour « gommer », 3 épaisseurs, annuler, tout effacer). Il part en **MMS** : une image PNG (visible par tout le monde) + un texte `✏️ Dessin⟦1:…⟧` qui contient les traits (`data/Drawing.kt`, ~4 caractères par point). Chez un destinataire qui a Lastappsmessage, la bulle **redessine le dessin trait par trait** (un toucher le rejoue). Les autres voient l'image suivie de ce texte codé. Il faut des données mobiles, comme pour toute photo.
- **Position** : un SMS avec un lien `maps.google.com/?q=lat,lon` (`data/Place.kt`), cliquable sur n'importe quel téléphone. Lastappsmessage l'affiche en carte (dessin de plan stylisé, un toucher ouvre l'appli Cartes). La permission de localisation n'est demandée qu'au premier usage, et une confirmation s'affiche avant l'envoi. Pas de Google Play Services, pas de suivi en direct.

## Autres pièces jointes et outils

Bouton de pièce jointe → **Photo**, **Photo + dessin**, **Dessin**, **Mini-vidéo**, **Position**, **Contact**, **Programmer l'envoi**.

- **Photo + dessin** : on choisit une photo (recadrée en 3:4) et on dessine dessus avec les mêmes outils que le dessin. Les traits sont aplatis dans un JPEG envoyé comme une photo : ils ne se rejouent pas chez le destinataire (seul le dessin sur fond blanc se rejoue).
- **Mini-vidéo** : l'appli caméra du téléphone filme 6 s en basse qualité (limite ~290 Ko demandée). Si le fichier dépasse 300 Ko, il n'est pas envoyé (limite habituelle des MMS). Envoi par MMS ; la bulle affiche une vignette, un toucher ouvre le lecteur vidéo.
- **Contact** : choisir un contact, puis le numéro à partager. Part en SMS lisible (`👤 Contact partagé / Nom : … / Tél : …`) ; chez un destinataire avec Lastappsmessage, carte avec « Ajouter » et « Appeler ».
- **Programmer l'envoi** : écrire le message, puis appui long sur Envoyer (ou menu pièce jointe) → dans 1 h, ce soir, demain, ou date et heure au choix. Le message apparaît dans la conversation avec « ⏰ Programmé » ; toucher longuement dessus → « Envoyer maintenant » ou « Annuler l'envoi programmé ». Géré par WorkManager (survit au redémarrage) : l'envoi peut avoir quelques minutes de retard selon l'économie d'énergie du téléphone.
- **Recherche dans la conversation** : loupe dans la barre du haut ; les résultats sont surlignés, flèches haut/bas et compteur « 2/5 ».

## Styles

Cinq styles au choix, chacun avec sa propre mise en page (pas seulement des couleurs) :

| | Normal | One UI | Samsung Messages | Windows 7 | iPhone |
|---|---|---|---|---|---|
| Barre du haut | standard | grand titre qui se réduit | grand titre qui se réduit | verre Aero (reflet net) | grand titre (liste) puis titre centré |
| Liste | d'origine | un seul bloc arrondi | à plat | séparateurs bleus | pastille bleue, chevron, aperçu sur 2 lignes |
| Bulles | arrondies | pilules, gris / mauve grisé | pilules, gris / mauve grisé | dégradé brillant + liseré | queue courbe, vertes (SMS) / grises |
| Heure | dans la bulle | à côté de chaque bulle | à côté de chaque bulle | dans la bulle | en-têtes « jour heure », « Distribué » |
| En-têtes de date | texte | texte gris | texte gris | filet bleu | texte gras centré |
| Saisie | d'origine | icône photo, champ avec smiley, onde / envoi turquoise | idem | champ à liseré, boutons carrés | « + » gris, champ à contour, envoi dans le champ |
| Bouton « nouveau » | étendu | rond gris foncé, bulle + « + » | idem | bouton Aero « Nouveau message » | icône dans la barre |
| Clavier | arrondi | très arrondi | arrondi | dégradé + liseré | rebord sombre sous les touches |

- **Windows 7** (Aero) : cadre de verre bleu autour d'un panneau blanc encadré (liste et messages), barre de titre vitrée avec reflets en biais et titre à halo clair, bouton « précédent » rond en verre, barre de commandes « Nouveau message / Organiser ▾ » (le menu ⋮) à la place du bouton flottant, ligne sélectionnée en dégradé bleu clair, avatars carrés encadrés, boutons gris en verre dont « Envoyer » en toutes lettres, clavier aux touches en dégradé. Approximation : pas de vrai flou de transparence, ni la police Segoe UI.
- **One UI et Samsung Messages** sont calés sur des captures de Samsung Messages (One UI 7) : pilules sans queue, heure à côté de chaque bulle, nom suivi d'une petite flèche et menu ⋮ (« Appeler »), noms en gras avec aperçu sur 2 lignes, pastilles orange, silhouette grise pour les numéros inconnus, clavier à touches blanches très arrondies avec entrée cyan. One UI garde en plus la liste en bloc arrondi ; Samsung Messages la garde à plat. L'appareil photo, le « + » et les catégories (Inbox) ne sont pas reproduits : l'appli n'a pas ces fonctions.
- Au premier lancement, un écran de bienvenue propose les cinq styles avec un aperçu ; un toucher applique le style immédiatement. Les permissions ne sont demandées qu'après ce choix.
- Ensuite : menu ⋮ → « Style de l'application ».
- Le clavier Lastappsmessage suit le style choisi.
- Tout est défini dans `ui/Styles.kt` (couleurs, formes, variantes de mise en page) ; la queue des bulles iPhone est dans `ui/BubbleShapes.kt`.

## Obtenir l'APK sans installer Android Studio

Mettre le dossier sur GitHub (dépôt privé possible) : l'onglet **Actions** lance `.github/workflows/apk.yml` et propose l'APK à télécharger (artefact « Lastappsmessage-apk »).

## Compiler

1. Ouvrir le dossier `bulle/` dans Android Studio (Ladybug ou plus récent, JDK 17).
2. Laisser Gradle synchroniser, puis lancer sur un **vrai téléphone avec carte SIM** (l'émulateur ne fait pas de vrais SMS/MMS).
3. Au premier lancement, accepter les permissions puis « Définir par défaut » : Android l'exige pour envoyer des MMS et recevoir des SMS.

## Limites connues

- Pas de RCS, de groupes, ni d'accusés de lecture (seulement envoyé / remis).
- L'historique MMS existant n'est pas importé (seuls les SMS le sont).
- Le MMS repose sur un encodeur maison (`telephony/Pdu.kt`) : à tester avec votre opérateur. Les limites de taille varient (300 Ko à 1 Mo).
- Double SIM : l'envoi utilise la SIM SMS par défaut du téléphone.
- Les pièces jointes autres que photo / audio s'affichent comme « Pièce jointe non prise en charge ».
- Google Play impose une déclaration spéciale pour les applis SMS par défaut.

## Structure

```
app/src/main/java/fr/bulle/sms/
  data/        Room (messages, réactions), format réponses/réactions, contacts
  telephony/   Sender (file d'attente + envoi), Receivers, Pdu (MMS), Inbox, Notifier
  media/       enregistrement et lecture audio, compression d'images
  ui/          écrans Compose (conversations, chat, nouveau message)
```

## Smileys et clavier

- Bouton smiley dans la zone de saisie : ouvre un clavier d'emojis intégré (onglet « Bulle » + 5 catégories).
- L'onglet « Bulle » contient 12 smileys dessinés en vectoriel (`ui/Emoji.kt`). Chacun envoie l'emoji Unicode équivalent dans le SMS, donc tous les téléphones le comprennent.
- Toucher une bulle ouvre le menu : réagir (6 emojis), répondre, copier, supprimer.

## Clavier complet

L'appli embarque son propre clavier AZERTY (`keyboard/`), utilisable dans **toutes** les applis, sans Internet ni collecte de données.

- Activation : menu ⋮ → « Activer le clavier Lastappsmessage », cocher l'appli, puis « Choisir le clavier ».
- Lettres, majuscule (toucher = une fois, appui long = verrouillage), majuscule automatique en début de phrase.
- Appui long sur a, e, u, i, o, c, y, n : variantes accentuées (à é è ê ç œ…) dans le bandeau du haut.
- Touche `?123` : chiffres et symboles ; touche ☺ : le clavier d'emojis, avec les smileys Bulle animés.
- Appui long sur la barre d'espace : changer de clavier.
- Champs numériques ou téléphone : le clavier s'ouvre directement sur les chiffres.
- **Saisie par glissement** : faire glisser le doigt de lettre en lettre sans le lever ; au relâchement le mot le plus probable est inséré (suivi d'un espace) et les autres propositions apparaissent dans le bandeau du haut pour le remplacer d'un toucher. Le dictionnaire est volontairement petit (`res/raw/words_fr.txt`, `words_en.txt`, `words_de.txt`, un mot ou plusieurs par ligne, du plus courant au moins courant) : remplacez-le par une liste plus complète pour de meilleurs résultats.
- **Dispositions** : AZERTY (français), QWERTY (anglais) et QWERTZ (allemand). Appui long sur la touche `,` pour passer de l'une à l'autre ; le nom de la disposition s'affiche sur la barre d'espace. Le choix est mémorisé. Le dictionnaire du glissement suit la disposition.
