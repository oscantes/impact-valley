# Project Rules

- When you finish a task and verify the changes, commit and push your changes to GitHub.
- Use clear, concise commit messages.
- for now, i'd like to continue with the web version of the game. so don't do anything that is android specific, like building apk files for newer versions.
- User testing is done on GitHub Pages after running `build_web.ps1 -PublishDocs` and pushing to GitHub, so do not start or leave a local web server (`serve_web.ps1`) running for the user. If the agent itself needs a local server and browser briefly to verify a UI/browser change, it may start one temporarily, stop the temporary local server immediately when done, and leave the browser subagent/tab idle (do not force-close the browser tab or kill the browser subagent, as closing the attached tab triggers target-closed errors).
- If a push is temporarily blocked by unrelated concurrent changes in the working tree, re-check automatically or stage only your own files and finish committing and pushing without waiting to be asked.
- When planning or implementing any new feature (physics, vehicle mechanics, visuals, audio, UI, or controls), model its behavior, feel, and visual/physical feedback closely after how it works—or would naturally work—in BeamNG.drive.
- Any new features or adjustments that change how the car handles (such as LSD lock, brake bias, anti-roll balance, steering/drift tuning, etc.) must be exposed and tunable in the in-game "VEHICLE SETUP" menu (with persistence and controller/keyboard/touch support).
- Whenever introducing or updating any moving graphic, 3D visual, or HUD object, match its update and interpolation frequency to the screen's full refresh rate (using vsync-aligned frame timing and interpolated render poses rather than 60 Hz physics ticks) to prevent micro-vibrations and stutter.
- When fixing a bug or making an improvement to a vehicle, check whether the same fix appropriately applies to all other vehicles and apply it consistently across them; do the same across all tracks/maps when fixing a track or map issue.
