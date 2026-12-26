# Skat

Desktop Skat for Windows 7: one player against the computer players Ludwig and Richard, following
the official German Skat rules (ISkO). Built with Java 11 and JavaFX 11; the user interface is German.

![Skat: the first trick of a game on the green table, the player's hand sorted by suit below](docs/screenshot.png)

Documentation: product decisions in `docs/decisions.md`, architecture in `docs/architecture.md`, UI terms in
`docs/terms.md`.

## Requirements

- JDK 27 as `JAVA_HOME` (Maven runs on it) and a JDK 11 toolchain in `~/.m2/toolchains.xml` (compiling, testing
  and running use it).
- For the Windows package only: the 32-bit Liberica JDK 11.0.20.1 Full (with JavaFX) in
  `.tools/jdk-x86/jdk-11.0.20.1-full`, or its folder given with `-Djdk.x86=...`.

## Build and run

| Command | Result |
|---|---|
| `./mvnw verify` | Compiles (warnings are errors), checks the code style with Checkstyle, runs the tests, checks the Javadoc for completeness |
| `./mvnw compile exec:exec` | Starts the game |
| `./mvnw -Ppackage package` | Windows 7 package `target/dist/Skat` (`Skat.exe`, 32-bit runtime, `Liesmich.txt`) and `target/Skat-<version>.zip` |

## License

[MIT License](LICENSE)
