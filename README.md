# Expense tracker (Android)

Native Android expense tracker with one project per renovation, wedding or site. Kotlin, Jetpack Compose, Material 3. Data stays on the phone, with CSV export. Google Sheet sync comes next.

Design and decisions: [docs/design.md](docs/design.md)

## Build and run

Needs JDK 17+ and the Android SDK (`local.properties` with `sdk.dir`, or `ANDROID_HOME`).

```sh
./gradlew :app:testDebugUnitTest   # ledger, money and CSV checks
./gradlew :app:installDebug        # on a connected phone or emulator
```
