/**
 * Skat: one player against the computer players Ludwig and Richard.
 */
module name.ulbricht.skat {
    requires javafx.controls;
    // javax.sound.sampled for the synthesized sounds
    requires java.desktop;
    // java.util.prefs for the settings
    requires java.prefs;

    // Only the JavaFX launcher needs access, to create the application class
    exports name.ulbricht.skat to javafx.graphics;
}
