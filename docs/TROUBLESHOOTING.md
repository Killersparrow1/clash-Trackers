# Troubleshooting & FAQ

## General issues

Before reporting an issue, try these steps:

1. Clear the app's cache and data.
2. Uninstall Clash Trackers and install it again.
3. If the issue still persists, report it on [GitHub Issues](https://github.com/Killersparrow1/clash-Trackers/issues) or ask for help in our Telegram group.

## Importing your village

**Nothing happens when I open the app.**
In Clash of Clans go to **Settings > Data Export > Copy**, then open Clash Trackers. Only a real village export is used, and each export is used once. If you already imported it, copy it again. You can also tap **Import village from clipboard**.

**It says the clipboard has no village.**
Something else was copied after the export. Copy the export again and open the app straight away.

**I play with more than one account.**
Switch account in Clash of Clans, copy its export and open the app again. Every export carries a player tag, so each tag becomes its own account.

**My timers look old.**
The app shows the village as of your last export. Copy a fresh export after you start or collect upgrades.

## Widgets

**A widget shows old or wrong times.**
- Allow exact alarms: **Settings > Apps > Clash Trackers > Alarms & reminders**.
- Set the app's battery usage to **Unrestricted** so the phone doesn't freeze the widget.
- Remove the widget and add it again.
- Open the app once after a reboot.

**A timer keeps counting after it finished.**
The widget redraws when a job finishes. If your phone delayed that redraw, open the app or wait for the next refresh. Turning off battery restriction for the app prevents it.

**The widget font or numbers look different from the app.**
Some launchers ignore the font a widget asks for. This depends on the launcher, not on the app.

**The widget is missing from the picker.**
Restart the launcher, or reboot the phone after an update.

## Notifications

**I get no alerts when an upgrade finishes.**
- Allow notifications for the app.
- Allow exact alarms and set battery usage to **Unrestricted**.
- Check the switches in **Settings > Notifications**. The Town Hall village and the Builder Base have separate switches.
- Alerts follow Do Not Disturb by default. Change this in the same screen.

**The alert sound is too loud or startles me.**
Open Android's notification settings for Clash Trackers, pick the channel (for example finish alerts) and change its sound or volume there.

**Tapping an alert opens the wrong app.**
**Settings > Notifications** has a switch that decides whether a tap opens Clash of Clans or Clash Trackers. The button on the alert opens the other one.

## Clash Companion (in-game import button)

**The golden button doesn't show.**
- Switch on the **Clash Companion** accessibility service (**Settings > Import assistant**).
- On Android 13 and newer, sideloaded apps may first need **App info > ⋮ > Allow restricted settings**.
- If you double-tapped the button to hide it, reopen the game.

**Google Play Protect blocks the install.**
Install the **PlayProtectSafe** APK from the release. It is the same app without the accessibility service, and it installs over the other one.

**Does the service read my screen?**
No. It only learns which app is in front, and nothing is sent anywhere.

## Shizuku sync issues

If Shizuku sync isn't working:

- Make sure Shizuku is running and connected through **Wireless Debugging**.
- If you're using Shizuku's rooted mode, switch to the **Wireless Debugging method** instead. Rooted mode is not supported for this feature.
- Turn it on in **Settings > Shizuku auto-import**, and grant the permission in the Shizuku app.
- Shizuku stops when the phone restarts, so start it again after a reboot.

## Online data and profile

**The profile, war or Stats cards are empty.**
Online data is off until you save your own key in **Settings > Online data**. Create the key on the [Clash of Clans developer site](https://developer.clashofclans.com) and allow the address the screen lists.

**It shows "last saved data".**
The game servers can't be reached or are in maintenance. Pull down to refresh later. Timers are not affected, because they come from the export.

**Is my key safe?**
It stays on the phone, is left out of backups and is never logged.

## Road to max and progress

**The percentages differ from another site.**
They are an estimate from your export plus ClashKing's game data. Potions, helpers, events and the Gold Pass are not counted. See *How Road to max is calculated* in the README.

**An item I just upgraded still shows the old level.**
Copy a fresh export. An upgrade in progress is not counted as done.

**New Town Hall or items are missing.**
**Settings > Game data > Check for new data** downloads the latest data without an app update.

## Updates

**How do I update?**
**Settings > Support > About > Check for updates** downloads the new APK and hands it to Android's installer. [Obtainium](https://github.com/ImranR98/Obtainium) also works.

**The update won't install over my version.**
Android only updates over an app with the same signing key. Debug builds (the `.dev` package) are a separate app and don't update the release one.

## Other questions

**Does the app need an account or collect data?**
No. There is no account, no ads and no tracking. Your village stays on the phone.

**Does it work on iPhone?**
No, it is an Android app.

**Is it official?**
No. It is unofficial and not endorsed by Supercell. See the Fan Content Policy at www.supercell.com/fan-content-policy.

**The app is not in my language.**
English and Russian are available in **Settings > Language**. See [Adding a language](../CONTRIBUTING.md#adding-a-language) to help.

## Reporting a bug

If the issue persists, open **Settings > Support > About > Report an issue**. The diagnostic report is copied for you. The bug form on GitHub asks for:

- A short description, with the steps to reproduce it if you can.
- Your phone and app version.
- The diagnostic report (paste it; it never includes your player tag or name).
- A screenshot or screen recording.

Please don't paste your village export, because it contains your player tag. This helps contributors investigate the problem faster.

## Still need help?

Report the issue on [GitHub Issues](https://github.com/Killersparrow1/clash-Trackers/issues) or reach out to the community through our Telegram group. We're happy to help!
