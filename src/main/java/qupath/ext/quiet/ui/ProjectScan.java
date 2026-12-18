package qupath.ext.quiet.ui;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import javafx.application.Platform;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import qupath.ext.quiet.export.OpenImages;
import qupath.lib.gui.QuPathGUI;
import qupath.lib.images.ImageData;

/**
 * Runs a read of project images off the JavaFX thread and hands the result back on it.
 */
final class ProjectScan {

    private static final Logger logger = LoggerFactory.getLogger(ProjectScan.class);

    private ProjectScan() {}

    /**
     * Capture which project images are open in a viewer. Call on the JavaFX thread.
     *
     * @param qupath the QuPath GUI
     * @return the open images of the current project
     */
    static OpenImages openImages(QuPathGUI qupath) {
        if (qupath == null || qupath.getProject() == null) {
            return OpenImages.none();
        }
        List<ImageData<BufferedImage>> images = new ArrayList<>();
        for (var viewer : qupath.getAllViewers()) {
            if (viewer.getImageData() != null) {
                images.add(viewer.getImageData());
            }
        }
        return OpenImages.of(qupath.getProject(), images);
    }

    /**
     * Run work on a daemon thread, then one of the two callbacks on the JavaFX thread.
     *
     * @param name   thread name, also used in the log
     * @param work   the work; must not touch the scene graph
     * @param done   receives the result on the JavaFX thread
     * @param failed receives whatever the work threw, on the JavaFX thread, after it was
     *               logged at ERROR
     * @param <T>    the result type
     */
    static <T> void run(String name, Callable<T> work, Consumer<T> done, Consumer<Throwable> failed) {
        Thread thread = new Thread(
                () -> {
                    T result;
                    try {
                        result = work.call();
                    } catch (Throwable t) {
                        logger.error("{} failed: {}", name, t.getMessage(), t);
                        Platform.runLater(() -> failed.accept(t));
                        return;
                    }
                    Platform.runLater(() -> done.accept(result));
                },
                name);
        thread.setDaemon(true);
        thread.start();
    }
}
