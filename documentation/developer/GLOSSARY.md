# QuIET developer glossary

One name per concept in new code, comments and docs. The project-wide rules are in
`agents/extension-team/shared/NAMING_AND_CONCEPTS.md` (QPSC monorepo); this file adds the terms
specific to QuIET and lists the names that must not change. Everything below was read from the
code; when the code changes, change this file in the same commit.

QuIET is past 1.0: besides the list at the end, a public method that scripts could call keeps a
`@Deprecated` wrapper that delegates to its replacement for at least one minor release, and a
changed default or unit that alters output is named in the release notes.

## Terms

| Concept | Use | Where |
|---|---|---|
| Category | the kind of export: Rendered, Mask, Raw, Tiled, Object Crops, Panel | `export/ExportCategory` |
| Config | the complete, immutable description of one export of one category, with a builder | `export/*ExportConfig`, `ObjectCropConfig` |
| Exporter | writes the files of one category for one image | `export/*Exporter` |
| Batch task | runs one category over the selected images, with progress and a result | `export/BatchExportTask`, `export/ExportResult` |
| Script generator | writes a standalone Groovy script that repeats an export without QuIET installed | `export/*ScriptGenerator` |
| Recipe | a saved set of one category's settings, used by Panel / Montage and reloadable later | `export/ExportRecipe`, `ui/PanelRecipePane` |
| Panel / cell | a Panel figure is a grid of cells; each cell shows one image rendered through the recipe | `export/PanelComposer`, `export/PanelCellGeometry` |
| Inset | a magnified region drawn inside a panel cell | `export/PanelInsetRenderer` |
| Manifest | the per-file, per-channel record of an export | `export/ExportManifest` |
| Methods text | the suggested methods paragraph built from what the export set or read | `export/MethodsText` |
| Advice | notes on common figure mistakes for the current selection and settings | `advice/` |
| Journal check | comparison of a panel figure with one journal's figure rules | `journal/` |
| Open images | the project entries open in a viewer; the wizard exports these from the viewer, and asks first when one has unsaved changes (save, export the saved copy, or cancel) | `export/OpenImages`, `ExportWizard.resolveOpenImages` |
| Pixel size | `pixelSizeUm` on parameters, locals and private members; public names that say `Microns` are frozen (see below) | |

## Look-alikes that stay separate

| Pair | Difference |
|---|---|
| config / preferences / recipe | one run's settings / the user's last-used settings / a named file of settings for one category |
| manifest (`export_manifest.csv`) / info file (`export_info.txt`) | machine-readable rows per file and channel / text for a person, ending with the methods paragraph |
| source pixel size / output pixel size | of the image / of the written file (source times the downsample); the manifest has both |
| scale bar (length in the image) / color scale bar (value range of a map) | `ScaleBarRenderer` / `ColorScaleBarRenderer` |
| rendered-output colors / UI colors | what is drawn into an exported figure is a setting of the export; `ui/ThemeColors` is only for the wizard's own controls |

## Never change

Contracts with saved preferences, with files users keep beside their figures, with recipes on
users' disks, with workflow steps already recorded in users' images, and with users' scripts.
Add to them; do not rename or remove.

- **Preference keys**: every key string in `preferences/QuietPreferences` (171 keys, prefix
  `quiet.`). The same strings are the keys of a recipe's `settings` map
  (`QuietPreferences.snapshotCategoryPreferences`), so a renamed key also breaks saved recipes.
- **Recipe JSON** (`export/ExportRecipe`, default name `quiet_<category>_recipe.json`):
  `schemaVersion`, `recipeType` (value `quiet-export-recipe`), `category`, `description`,
  `createdTimestamp`, `settings`.
- **Enum constant names stored in preferences, recipes and scripts**: `ExportCategory`
  (`RENDERED`, `MASK`, `RAW`, `TILED`, `OBJECT_CROPS`, `PANEL`) and `OutputFormat` (`PNG`,
  `TIFF`, `JPEG`, `OME_TIFF`, `OME_TIFF_PYRAMID`, `SVG`), with their file extensions (`png`,
  `tif`, `jpg`, `ome.tif`, `svg`), and the constant names of the other enums a config holds.
- **Files written beside an export**: `export_info.txt`, `panel_figure_info.txt`,
  `mask_legend.txt`, `export_manifest.csv`, `selection.csv`.
- **Manifest columns** (`ExportManifest`): `output_file`, `panel_cell`, `source_image`,
  `source_file`, `source_size_bytes`, `source_modified`, `region_x`, `region_y`, `region_width`,
  `region_height`, `downsample`, `source_pixel_size_um`, `output_pixel_size_um`,
  `pixel_size_source`, `display_mode`, `channel`, `channel_color`, `display_min`, `display_max`,
  `fraction_below_min`, `fraction_above_max`, `clipping_measured_at_downsample`, `scaling`,
  `scale_bar_um`. The `selection.csv` columns written by `RepresentativeRanking`.
- **Workflow step names**: `Object Overlay Export`, `Density Map Export`, `Classifier Export`,
  `Rendered Image Export`, `Mask Export`, `Raw Image Export`, `Tiled Export`,
  `Object Crop Export`, `Panel / Montage Export`.
- **Public API in `export/`** that scripts and other code can call: the `BatchExportTask`
  factories (`forRendered`, `forMask`, `forRaw`, `forPanel`, ...), every `*ExportConfig` and
  `ObjectCropConfig` builder method and accessor, the exporters' public static methods
  (`exportObjectCrops`, `exportMask`, `exportRaw`, `exportTiled`, `exportPanel`, ...), and the
  accessor names of the public records (`ImageContext`, `ExportManifest.Source`,
  `PanelCellGeometry.Placement`, `PublicationAdviceChecker.PanelCell`), including the ones that
  say `Microns`.
- **Generated scripts**: a script copied from an earlier version must still run, so the output
  of a script generator changes only to follow a change in what the export itself writes.
- **Window titles** `QuIET - Image Export Wizard`, `QuIET - Representative Images` and
  `QuIET - Unsaved Changes in Open Image`: saved
  window positions are keyed on the title.

Nothing is written to an image except the workflow step (to the viewer's data for an open
image, to the saved data otherwise). No measurement or metadata key is written.
