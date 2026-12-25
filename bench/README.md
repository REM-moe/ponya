# Speed tests

`results.html` holds the before-and-after numbers measured on a Galaxy Z Flip3.

The heavy test models are not in this repository:

- `python3 make_heavy.py` writes two bumpy spheres, 100 thousand and 1 million triangles.
- DamagedHelmet, ToyCar and BrainStem come from the Khronos
  [glTF-Sample-Assets](https://github.com/KhronosGroup/glTF-Sample-Assets) repository.

To try them inside the app, copy each file to `android/app/src/bench/assets/` with the
name `bench-<Name>.glb` and run `./gradlew assembleBench`. They then show up in the
model picker as "Test model". The normal build never includes them.
