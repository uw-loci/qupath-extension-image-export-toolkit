package qupath.ext.quiet.export;

import java.awt.image.BufferedImage;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import qupath.lib.images.ImageData;
import qupath.lib.projects.Project;
import qupath.lib.projects.ProjectImageEntry;

/**
 * The project images that are open in a viewer, by entry ID, captured at one moment.
 *
 * <p>A scan or an export reads an entry through {@link #read}: an open entry is answered
 * with the viewer's image data, which holds the user's unsaved changes and is never closed
 * here; any other entry is read from its saved data and closed afterwards.
 */
public final class OpenImages {

    private static final Logger logger = LoggerFactory.getLogger(OpenImages.class);

    private static final OpenImages NONE = new OpenImages(Map.of());

    private final Map<String, ImageData<BufferedImage>> byEntryId;

    /** True when open entries are to be read from their saved data all the same. */
    private final boolean readSavedCopies;

    private OpenImages(Map<String, ImageData<BufferedImage>> byEntryId) {
        this(byEntryId, false);
    }

    private OpenImages(Map<String, ImageData<BufferedImage>> byEntryId, boolean readSavedCopies) {
        this.byEntryId = byEntryId;
        this.readSavedCopies = readSavedCopies;
    }

    /**
     * The same open images, for an export the user asked to make from the saved copies:
     * {@link #get} and {@link #read} then answer with saved data, while {@link #live} still
     * names the viewer's image data, so a workflow step is not written behind the viewer.
     *
     * @return a capture that reads every entry from its saved data
     */
    public OpenImages readingSavedCopies() {
        return byEntryId.isEmpty() ? this : new OpenImages(byEntryId, true);
    }

    /**
     * @param entry a project entry
     * @return the viewer's image data when the entry is open in a viewer, whatever is read
     *         for the export; otherwise null
     */
    public ImageData<BufferedImage> live(ProjectImageEntry<BufferedImage> entry) {
        return entry == null ? null : byEntryId.get(entry.getID());
    }

    /**
     * Work done on one image's data.
     *
     * @param <T> the result type
     */
    @FunctionalInterface
    public interface Reader<T> {
        /**
         * @param imageData the image data to read
         * @return the result
         * @throws Exception if the read fails
         */
        T apply(ImageData<BufferedImage> imageData) throws Exception;
    }

    /**
     * @return a capture with no open image, so every entry is read from its saved data
     */
    public static OpenImages none() {
        return NONE;
    }

    /**
     * Capture the open images of a project.
     *
     * @param project      the project, or null
     * @param viewerImages the image data of each viewer; null elements are skipped
     * @return the capture; images that belong to no entry of the project are left out
     */
    public static OpenImages of(
            Project<BufferedImage> project, Collection<? extends ImageData<BufferedImage>> viewerImages) {
        if (project == null || viewerImages == null || viewerImages.isEmpty()) {
            return NONE;
        }
        Map<String, ImageData<BufferedImage>> map = new HashMap<>();
        for (ImageData<BufferedImage> imageData : viewerImages) {
            if (imageData == null) {
                continue;
            }
            ProjectImageEntry<BufferedImage> entry = project.getEntry(imageData);
            if (entry != null) {
                map.putIfAbsent(entry.getID(), imageData);
            }
        }
        return map.isEmpty() ? NONE : new OpenImages(Map.copyOf(map));
    }

    /**
     * @param entry a project entry
     * @return the viewer's image data when the entry is open and is to be read from the
     *         viewer, otherwise null
     */
    public ImageData<BufferedImage> get(ProjectImageEntry<BufferedImage> entry) {
        return entry == null || readSavedCopies ? null : byEntryId.get(entry.getID());
    }

    /**
     * Read one entry: the viewer's image data when it is open, otherwise its saved data,
     * which is closed when the reader returns or throws.
     *
     * @param entry  the entry to read
     * @param reader the work to do on its image data
     * @param <T>    the result type
     * @return what the reader returned
     * @throws Exception if the saved data cannot be read or the reader throws
     */
    public <T> T read(ProjectImageEntry<BufferedImage> entry, Reader<T> reader) throws Exception {
        ImageData<BufferedImage> open = get(entry);
        if (open != null) {
            return reader.apply(open);
        }
        ImageData<BufferedImage> saved = entry.readImageData();
        try {
            return reader.apply(saved);
        } finally {
            close(saved, entry.getImageName());
        }
    }

    /**
     * Image type of an entry without reading its objects: the viewer's when the entry is
     * open, otherwise the type recorded in its data file.
     *
     * @param entry the entry
     * @return the type; UNSET when the entry has no saved data; null when its data file
     *         could not be read
     */
    public ImageData.ImageType imageType(ProjectImageEntry<BufferedImage> entry) {
        ImageData<BufferedImage> open = get(entry);
        return open != null ? open.getImageType() : ImageTypeReader.readForEntry(entry);
    }

    /**
     * Close image data that was read from an entry, logging instead of throwing.
     *
     * @param imageData the image data, or null
     * @param name      the image name for the log
     */
    public static void close(ImageData<BufferedImage> imageData, String name) {
        if (imageData == null) {
            return;
        }
        try {
            imageData.close();
        } catch (Exception e) {
            logger.warn("Error closing the image data of {}: {}", name, e.getMessage());
        }
    }
}
