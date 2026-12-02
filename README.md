# Skat

Desktop Skat for Windows 7: one player against the computer players Ludwig and Richard, following
the official German Skat rules (ISkO). Built with Java 11 and JavaFX 11; the user interface is German.

![Skat: the first trick of a game on the green table, the player's hand sorted by suit below](docs/screenshot.png)

Product decisions are recorded in `docs/decisions.md`, the structure and milestones in
`docs/architecture.md`, the UI terms in `docs/terms.md`. The player instructions shipped with the
game are in `src/packaging/readme-player.txt` (German).

## Requirements

- JDK 27, with `JAVA_HOME` pointing to it: Maven runs on it.
- A JDK 11 entry in `~/.m2/toolchains.xml`: compiling, testing and running use it.

  ```xml
  <toolchains>
      <toolchain>
          <type>jdk</type>
          <provides>
              <version>11</version>
          </provides>
          <configuration>
              <jdkHome>/path/to/jdk-11</jdkHome>
          </configuration>
      </toolchain>
  </toolchains>
  ```

- For the Windows package only: the 32-bit Liberica JDK 11.0.20.1 Full (with JavaFX) in
  `.tools/jdk-x86/jdk-11.0.20.1-full`, or its folder given with `-Djdk.x86=...`.

Maven itself is provided by the Maven Wrapper.

## Build and run

| Command | Result |
|---|---|
| `./mvnw verify` | Compiles (warnings are errors), checks the code style with Checkstyle, runs the tests, checks the Javadoc for completeness |
| `./mvnw compile exec:exec` | Starts the game |
| `./mvnw -Ppackage package` | Windows 7 package `target/dist/Skat` (`Skat.exe`, 32-bit runtime, `Liesmich.txt`) and `target/Skat-<version>.zip` |

On Windows use `mvnw.cmd` instead of `./mvnw`.

The picture at the top of this file is rendered without a window:
`./mvnw test -Dtest=ReadmeScreenshotTest -Dscreenshot=docs/screenshot.png`.

The package runs on 32- and 64-bit Windows 7 and newer without installation: unzip and start
`Skat.exe`. Settings are stored with `java.util.prefs` under the node `name/ulbricht/skat`; on Windows
that is the registry key `HKEY_CURRENT_USER\Software\JavaSoft\Prefs\name\ulbricht\skat`.

## Icons

The application icon (two fanned cards, hearts and acorns, on the green table) is drawn by
`tools/IconGenerator.java`. After changing the motif, regenerate the icons with JDK 27 from the project
root and commit them:

```
java tools/IconGenerator.java
```

It writes the window icons `src/main/resources/name/ulbricht/skat/icons/app-<size>.png` (16 to 256
pixels) and `src/packaging/windows/skat.ico`, which Launch4j puts into `Skat.exe`.

## License

[MIT License](LICENSE)
