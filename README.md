# Ponya: 3D Widget Maker

Real 3D objects that move on your Android home screen. Free, no ads, no account.

![Ponya](store/feature-1024x500.png)

Ponya is a widget maker built around a 3D engine. Pick a model, or import your own
`.glb` file, drag it where you want it, add a clock or the weather, choose how it
moves, and put it on your home screen.

<p>
  <img src="store/listing-1.png" width="24%" alt="3D widgets that feel alive">
  <img src="store/listing-3.png" width="24%" alt="Stack moves and loop them">
  <img src="store/listing-2.png" width="24%" alt="Real widgets with a 3D face">
  <img src="store/listing-4.png" width="24%" alt="Your 3D files, your photos">
</p>

Video: [watch on YouTube](https://www.youtube.com/watch?v=QTN3OGieuos), or see
[`store/ponya-preview.mp4`](store/ponya-preview.mp4).

## What it does

- Three widget sizes: 2 × 2, 4 × 2 and 4 × 4, all resizable.
- Six built-in models, plus any `.glb` file you import, including its own animations.
- Moves you can stack and loop: spin, revolve, rock, float, jump, fall, tumble.
- Text you can drag anywhere: time, date, battery, weather, steps, next event, alarm, countdown, a note and more.
- Backgrounds: colour, gradient, glass, stars or your own photo.
- Plays always, or only when you tap it.

## How it works

An Android widget cannot run a 3D engine: it is only a picture and a few text views
that another app (the home screen) draws. So Ponya runs the engine inside the app:

1. [Filament](https://github.com/google/filament) draws the model off-screen.
2. The picture is combined with the background and shadow.
3. The result is sent to the widget, up to about 30 times a second while it moves.

A foreground service keeps "Always" widgets moving while the app is closed.
The code is small and lives in `android/app/src/main/java/app/orb/toys/`:

| File | What it holds |
|---|---|
| `Renderer.kt` | The off-screen 3D engine |
| `Scene.kt` | Turning a design into one finished picture |
| `Widgets.kt` | The widgets, the frame loop and the service |
| `Design.kt` | What a design is, and how designs are saved |
| `Data.kt` | Text sources: weather, steps, calendar and the rest |
| `MainActivity.kt` | The app's screens (Jetpack Compose, Material 3) |

## Build it

You need Android Studio (or JDK 21 and the Android SDK).

```sh
cd android
./gradlew assembleDebug
```

The APK lands in `android/app/build/outputs/apk/debug/`. A release build needs your
own signing key: put `upload.jks` and a `keystore.properties` next to it in `android/`.
Neither is in this repository.

## What else is here

- `store/`: the Play Store listing images, the feature graphic and the page they are made from (`slides.html`).
- `video/`: the listing video, made with [Remotion](https://www.remotion.dev). `npm install`, then `npx remotion render Preview out.mp4`.
- `brand/`: the icon.
- `bench/`: speed measurements and how to repeat them.
- `privacy.html`: the privacy policy. Also at [REM-moe/ponya-privacy](https://github.com/REM-moe/ponya-privacy).

## Privacy

No accounts, no ads, no analytics. The only thing that leaves the phone is an
approximate location, sent to [Open-Meteo](https://open-meteo.com) when you choose
the Weather text.

## Credits

The built-in 3D models were made by these artists and shared on Sketchfab under
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). They are not covered by
this repository's MIT licence.

| Model | Artist |
|---|---|
| [Mushroom Potion](https://sketchfab.com/3d-models/731600a7ec984f06a7f8ea248850859a) | Ergoni |
| [Magical Find](https://sketchfab.com/3d-models/944ad1c760b14f3ca4f5a6039744bfdf) | Ergoni |
| [Choco Bunny](https://sketchfab.com/3d-models/583deedf74ab4df4a3f102b123d3382e) | Ergoni |
| [Juice Carton Shop](https://sketchfab.com/3d-models/537db214710c4968a919a3c40ee6d18f) | Ergoni |
| [Halloween](https://sketchfab.com/3d-models/2ec65917ad7f4568850260567172cf10) | LeafChan |
| [Cloud Station](https://sketchfab.com/3d-models/26f81b24d83441ba88c7e80a52adbaaf) | Alexa Kruckenberg |

## Licence

Code: [MIT](LICENSE). Made by Melamphic AI Pvt Ltd.
