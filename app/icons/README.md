# Extra app icons

Every PNG in this folder becomes one more choice in Settings > Personalization > App icon.
The file name is the label ("Hand drawn.png" shows as "Hand drawn").

- A square picture, 768 x 768 or larger. The launcher cuts the corners and a thin margin away, so keep the
  important artwork away from the edges.
- Push the file and run Build APK. Nothing else to change: the generateAltIcons task in app/build.gradle.kts
  writes the resources and the launcher entry.
