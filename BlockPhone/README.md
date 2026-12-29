# BlockPhone (Fabric, Minecraft 1.21.1)

**Status:** the game logic, call logic and phone screen were run and tested on their own, and the
voice code compiles against Simple Voice Chat's API. The Minecraft parts have **not been compiled
or played yet**. Expect to fix something on the first build.

## Get the .jar

**Without installing anything (GitHub):**
1. Make a new repository on github.com.
2. Upload everything in this folder, including the hidden `.github` folder.
3. Open the **Actions** tab, wait for "Build mod", and download `blockphone-jar`.
4. Unzip it. Use the jar whose name does not end in `-sources`.

**On your computer:** install JDK 21 and Gradle 8.11 or newer, then run `gradle build`.
The jar appears in `build/libs/`.

If the build fails, send the first error it prints.

## Install
Put these in the `mods` folder of **the server and every player**:
- this mod
- Fabric API (1.21.1)
- Simple Voice Chat (Fabric 1.21.1): https://modrinth.com/plugin/simple-voice-chat

Install Fabric Loader first. A LAN world also works: the host is the server.
Everyone needs working voice chat (press V in game to set up the microphone).

## Play
Craft the phone (I = iron ingot, G = glass pane, R = redstone), or take it from the
creative Tools tab:

    I G I
    I R I
    I I I

The phone only has to be in your inventory. Both hands stay free.

| Key | Action |
|---|---|
| G | Take the phone out / put it away |
| Sneak + G | Move it to the other side of the screen |
| H | Use the phone (click the buttons) |
| Arrows or WASD | Play Snake / Pong |

- **Calls:** open Calls and press the green button. The star marks a friend and pins them to the top.
- **On a call:** mute, speaker (people near you can hear the call), games, flip camera,
  quick messages, add someone (up to 6), end.
- **Games:** Snake solo or versus, Pong against the CPU or a friend.

The "video" is drawn from your friend's skin, armour, held item and whether they're talking.
It is not a live view of their world.

## Checking the logic without Minecraft
`tools/CoreTest.java` tests games and calls. `tools/Preview.java` draws the screens to a PNG.
`tools/make_assets.py` regenerates the model and textures.
