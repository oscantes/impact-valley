# Project Rules

- When you finish a task and verify the changes, commit and push your changes to GitHub.
- Use clear, concise commit messages.
- for now, i'd like to continue with the web version of the game. so don't do anything that is android specific, like building apk files for newer versions.
- User testing is done on GitHub Pages after running `build_web.ps1 -PublishDocs` and pushing to GitHub, so do not start or leave a local web server (`serve_web.ps1`) running for the user. If the agent itself needs a local server briefly to verify a browser/UI change faster, it may start one temporarily and stop it when done.
- If a push is temporarily blocked by unrelated concurrent changes in the working tree, re-check automatically or stage only your own files and finish committing and pushing without waiting to be asked.
- When planning or implementing any new feature (physics, vehicle mechanics, visuals, audio, UI, or controls), model its behavior, feel, and visual/physical feedback closely after how it works—or would naturally work—in BeamNG.drive.
