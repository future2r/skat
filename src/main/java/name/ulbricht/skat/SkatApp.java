package name.ulbricht.skat;

import javafx.application.Application;
import javafx.stage.Stage;

import name.ulbricht.skat.ui.MainWindow;

/**
 * JavaFX application that shows the main window.
 */
public final class SkatApp extends Application {

    @Override
    public void start(final Stage stage) {
        MainWindow.show(stage);
    }
}
