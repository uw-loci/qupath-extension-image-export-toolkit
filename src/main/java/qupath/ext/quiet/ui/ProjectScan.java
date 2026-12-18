package qupath.ext.quiet.ui;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import qupath.ext.quiet.export.OpenImages;
import qupath.ext.quiet.model.JobOutcome;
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
     * Run work through {@link BackgroundJob}, then one of the two callbacks on the JavaFX thread.
     *
     * @param name   thread name, also used in the log
     * @param work   the work; must not touch the scene graph
     * @param done   receives the result on the JavaFX thread
     * @param failed receives the outcome when the work did not finish, on the JavaFX thread;
     *               whatever it threw was already logged at ERROR
     * @param <T>    the result type
     */
    static <T> void run(String name, Callable<T> work, Consumer<T> done, Consumer<JobOutcome> failed) {
        BackgroundJob.startWithResult(name, logger, null, work, (outcome, value) -> {
            if (outcome.isOk()) {
                done.accept(value);
            } else {
                failed.accept(outcome);
            }
        });
    }
}
