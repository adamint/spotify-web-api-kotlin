# Contributing

For a bug, include the library version, target, and a minimal repro. If a change affects a Spotify endpoint, link the
official reference for the affected tier and add an offline regression. Don't include tokens or account details.

The build uses Gradle 9.9.3, Kotlin 2.5.0, and AGP 9.5.3 with the KMP Android library plugin.
Run `./gradlew spotlessApply` before pushing Kotlin changes.

Run the wrapper with JDK 21 and install JDK 17 for the build toolchain:

```shell
./gradlew -PfastJvm=true fastTest
```

For an intentional public API change, run `./gradlew updateKotlinAbi` in the full build and commit the reviewed
`api/` diff with your change. See the [testing guide](docs/guides/testing.md) for the toolchain and check command.

For full, Android, and live tests, see [TESTING.md](TESTING.md). For documentation changes, run:

```shell
python -m pip install -r requirements-docs.txt
python -m zensical build --strict
```

Report vulnerabilities privately; see the [security policy](.github/SECURITY.md).
