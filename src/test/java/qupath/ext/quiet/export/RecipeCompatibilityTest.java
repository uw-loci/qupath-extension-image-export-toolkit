package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.net.URISyntaxException;
import org.junit.jupiter.api.Test;
import qupath.ext.quiet.preferences.QuietPreferences;

/** Recipes saved by an earlier release keep loading. */
class RecipeCompatibilityTest {

    private static File resource(String name) throws URISyntaxException {
        return new File(RecipeCompatibilityTest.class.getResource(name).toURI());
    }

    @Test
    void renderedRecipeSavedBy151PassesTheCompletenessCheck() throws Exception {
        var recipe = ExportRecipe.loadFromFile(resource("recipe-1.5.1-rendered.json"));
        assertEquals(ExportCategory.RENDERED, recipe.getCategory());
        assertEquals(java.util.List.of(),
                QuietPreferences.missingRecipeKeys(ExportCategory.RENDERED, recipe.getSettings()));
    }

    @Test
    void recipeMissingAnOriginalKeyIsStillIncomplete() throws Exception {
        var settings = new java.util.LinkedHashMap<>(
                ExportRecipe.loadFromFile(resource("recipe-1.5.1-rendered.json")).getSettings());
        settings.remove("quiet.rendered.downsample");
        assertEquals(java.util.List.of("quiet.rendered.downsample"),
                QuietPreferences.missingRecipeKeys(ExportCategory.RENDERED, settings));
    }
}
