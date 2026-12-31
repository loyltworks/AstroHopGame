# Astro Hop

Offline vertical jumper. `:AstroHop` is the library, `:app` is a small demo that opens it.

## Use it in an app

```kotlin
dependencies { implementation(project(":AstroHop")) }
```

```kotlin
AstroHop.launch(context)   // import com.loyltworks.astrohop.game.AstroHop
```

The library declares its own activity and needs no permissions. Back returns to the caller.

## Where things are (`com.loyltworks.astrohop.game`)

| Package | iOS source | Contents |
| --- | --- | --- |
| `model` | `AstroHopConfig`, `AstroHopModels` | Physics constants, 10 stages, entities |
| `engine` | `AstroHopVM` (simulation) | Physics, collisions, spawning, combo, unlocks. No Android code |
| `viewmodel` | `AstroHopVM` (settings) | Engine, sound and settings for the screen |
| `ui` | `AstroHopView`, `AstroHopCosmicComponents` | Activity, frame loop and touch, canvas renderer, laser ring |
| `data`, `audio` | `UserDefaults`, `PlayZoneAudioService` | SharedPreferences, SoundPool |

Screens are XML in `res/layout`. Sounds are WAV files in `res/raw`; replace a file, keeping its name, to change a sound.

Run the unit tests with `gradlew :AstroHop:testDebugUnitTest`.

The bundled Nunito font is under the SIL Open Font License (`AstroHop/licenses/Nunito-OFL.txt`).
