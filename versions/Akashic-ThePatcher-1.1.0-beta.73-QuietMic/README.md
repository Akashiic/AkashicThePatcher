# Akashic-ThePatcher 1.1.0-beta.73 — QuietMic

A player without a working microphone no longer gets a stutter every 3 seconds. It is beta.72 plus one transformer (`module/voice`) for the versions of AkashicVoiceChat that have no microphone search of their own.

## The defect

If the microphone of the configuration was not there, AkashicVoiceChat asked for one every 3 seconds, for ever. The chosen name of another computer in the pack's configuration was enough. The mod did not try the computer's other microphones. It went straight to OpenAL, which answers while it holds the lock of the game's sound. The game waits for the same lock in its next sound.

## What changes (`Microphones`)

| | Before | After |
| --- | --- | --- |
| The chosen microphone is gone | OpenAL's default | the system's microphone by JavaSound, then by OpenAL, then the other microphones |
| Nothing opens | again every 3 s | after 3, 6, 15, 30 s, then once a minute |
| OpenAL failed and made the game wait | again every 3 s | not before 2, 5, then 10 minutes |
| The player chooses a microphone in the menu | at once | at once |

* What records the computer's own sound ("Stereo Mix", an audio cable) is not taken by its name, nor as the system's microphone when there is nothing else. It still opens if the player chose it, or if it is the system's microphone on a computer that has others too: JavaSound does not say which one that is.
* The configuration is not changed: the chosen microphone comes first again as soon as it is there and the search runs again.
* A microphone that works is not touched. Voice packets, keys and sound are not touched.
* With `captureBackend=javasound` or `openal` only the wait between two tries changes.

The version of AkashicVoiceChat with its own search has another shape. It is recognized and left alone.

A class with another shape is left as it is, with a line in the log. Kill-switch: `-Dakashic.voice.disable=true`.

## Build

From the repository root, with Java 8 and 21 JDKs and the libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.73-QuietMic/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  'releases/v1.1.0-beta.72-LagFinder/!Akashic-ThePatcher-1.1.0-beta.72-LagFinder.jar' /path/to/new.jar
```

## Gates (`test/check.sh`)

All pass on Java 8 and Java 21:

* the build gives the same bytes twice, and only the listed entries of the JAR differ from beta.72;
* `VoiceGate`: the real transformer on fixtures with the calls of the mod. The original asks OpenAL about 100 times in 5 minutes and never finds the other microphone. The changed one tries 60 to 66 times in an hour, finds a microphone that is plugged in, keeps the player's choice and never takes "Stereo Mix".

## Tried in the game

The pack TEOF 7.9 on Linux with Java 21, single player, no microphone at all. Tries in the first two and a half minutes after the voice session started:

| | Tries | When |
| --- | --- | --- |
| beta.72 | 52 | every 3 s |
| beta.73 | 6 | at once, then after 3, 6, 15, 30 and 60 s |

OpenAL answers at once on that computer, so the stutter itself was not seen there. It was reproduced with the `VoiceClient` and `AutoCaptureBackend` of the pack's JAR and a made-up OpenAL that takes 300 ms to fail: before, the game's side waited 300 ms in each try; after, only in the first one. The classes of the new version of the mod come out unchanged.

Not tried: Windows, a real microphone, a server with players.
