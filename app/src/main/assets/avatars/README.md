# Profile pictures (DP)

Every image in this folder is offered as a profile picture in the account list (tap the profile button, then **DP**).
The app reads the folder at run time, so adding a picture needs no code change.

## Adding a picture

1. Put the image in this folder.
2. Name it with letters, digits, `_` or `-` only, for example `hog_rider.webp`. The grid is sorted by file name.
3. Use PNG, WebP or JPG. WebP is best.
4. Make it about 256 px on the longest side and trim empty transparent margins first. Larger files work but make the app bigger.
5. Commit it to `dev`.

## Replacing or removing

- To replace a picture, overwrite the file and keep the same name.
- To remove one, delete the file. Accounts that had picked it go back to their Town Hall picture.
- Renaming a file counts as removing the old name, so accounts that picked it fall back to the default.

## Rules

- Only add pictures you are allowed to use. The current set comes from the Supercell Fan Kit and is credited in the app's About screen.
- Do not add anything that shows a real person or private content.
- Keep the total small: check `du -sh app/src/main/assets/avatars` before committing.

## Where the code is

`ui/AccountAvatar.kt` lists and loads the pictures; `ui/TimerDashboard.kt` draws the profile button and the picker.
