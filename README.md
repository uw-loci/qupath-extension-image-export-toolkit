# QuIET - QuPath Image Export Toolkit

[![Release](https://img.shields.io/github/v/release/uw-loci/qupath-extension-image-export-toolkit?include_prereleases)](https://github.com/uw-loci/qupath-extension-image-export-toolkit/releases)
[![License](https://img.shields.io/github/license/uw-loci/qupath-extension-image-export-toolkit)](LICENSE)

A [QuPath](https://qupath.github.io/) extension that turns annotated whole-slide images into **publication-ready figures**, **review images for collaborators**, and **training datasets for machine learning** -- in batch, without writing an export script.

A guided wizard walks you from "I have an annotated project" to finished files: composite figures with scale bars and panel labels, segmentation masks for training or QC, raw pixel data at any resolution, image+label tile pairs for deep-learning frameworks, per-object crops for cell-type classifiers, and multi-image panel figures that arrange many project images into a single montage. Every single-image export also writes a self-contained Groovy script, so the same settings can be re-run, version-controlled, or shared with a collaborator who doesn't have QuIET installed (see *Script Generation* for what a script does not reproduce).

<!-- TODO(v1.0.0 docs): regenerate QUIET-interface.png and RenderedImageExport.png on a
     running QuPath with the v1.0.0 jar. The Step 1 category picker shows five cards
     (Rendered, Mask, Raw, Tiled, Object Crops); Panel / Montage is a separate menu
     item with its own wizard, not a card here. -->
![QuIET interface (Step 1 category picker: Rendered, Mask, Raw, Tiled, Object Crops)](documentation/images/QUIET-interface.png)

<div align="center">

↓ &nbsp; *e.g.* &nbsp; ↓

</div>

![Configure Export - Rendered Image on Windows, with Image Settings and Split Channel Export open beside the QUAREP-LiMi guidelines panel, which reports 8 fluorescence images scanned](documentation/images/RenderedImageExport.png)

## Requirements

- **QuPath 0.7.0** or later
- Java 21+

## Installation

### From the catalog (recommended)

Updates are offered there too.

1. In QuPath, open `Extensions > Manage extensions > Manage extension catalogs > Add catalog` and add `https://github.com/uw-loci/qupath-catalog-mikenelson` (LOCI QuPath Extensions).
2. In **Manage extensions**, install **QuIET - Image Export Toolkit**.
3. Restart QuPath.

### By hand

1. Download the latest `qupath-extension-image-export-toolkit-*-all.jar` from [Releases](https://github.com/uw-loci/qupath-extension-image-export-toolkit/releases)
2. Drag the JAR onto the running QuPath window, **or** copy it into your QuPath `extensions/` directory
3. Restart QuPath

The extension appears under **Extensions > QuIET**, with two menu items: **Image Export...** and **Panel / Montage Export...**

> Both menu items are disabled until a project with at least one image is open.

## Quick Start

1. Open a QuPath project containing annotated images
2. Go to **Extensions > QuIET > Image Export...**
3. **Step 1** -- Choose an export category. There are **five** categories: Rendered, Mask, Raw, Tiled, and Object Crops.

![Step 1 Select Export Category screen with five cards: Rendered Image, Label / Mask, Raw Image Data, Tiled Export (ML), and Object Crops (Classification)](documentation/images/export-category-picker.png)

4. **Step 2** -- Configure export settings (grouped into collapsible sections). A QUAREP-LiMi guidelines panel on the right provides context-sensitive recommendations based on your project's images.
5. **Step 3** -- Select images, choose output directory, review Publication Advice, and click **Export**

When the export finishes, the bottom of the wizard reads `Exported N images.` and the output folder (`exports/<category>` inside the project, unless you chose another) opens in your file browser. It holds the exported files and a metadata file (`export_info.txt`, or `mask_legend.txt` for masks). Rendered exports also get `export_manifest.csv`.

All five categories use this **3-step** flow. Composing a multi-image figure is a separate **Extensions > QuIET > Panel / Montage Export...** menu item with its own **3-step** flow -- see *Making a panel figure* below.

Every single-image export also generates a **Groovy script** that you can copy, save, and re-run from QuPath's built-in script editor -- no extension required. **Copy Script** and **Save Script...** are on the last step in Advanced mode.

**Simple vs Advanced mode** -- the navigation bar has a Simple / Advanced toggle. Simple mode (the default on first run) hides rarely-used controls to reduce clutter; Advanced mode exposes every option. Hidden controls keep their values, and those values still apply to the export. The toggle persists across QuPath sessions and applies to every step. If a section below seems to be missing settings, flip to Advanced.

**Making a panel figure** -- The **Panel / Montage Export...** menu item builds one combined figure from several images in your project. It opens its own wizard with a **3-step** flow: (1) select the images you want in the figure, (2) choose a *recipe* -- a recipe is the saved settings for how one image is exported, and the same recipe is applied to every image you picked -- and (3) lay out the grid (rows and columns, spacing, background color, optional captions). QuIET renders every image the same way and tiles them into one file. You do not need to export each image separately or assemble the figure by hand in another program. See the **Panel / Montage** section below.

---

## What's new

**Unreleased (on main, release pending)** -- A record of every export, advice on common mistakes, a color vision preview, and drawing and layout additions:

*A record you can keep with the figure*
- **Rendered** and **Panel / Montage** exports write `export_manifest.csv`: for each output file and channel, the source image and file, the region, the source and output pixel size, the display range actually used (also for **Per-Image Saved Settings**), and the fraction of pixels below and above that range.
- `export_info.txt` and `panel_figure_info.txt` end with a suggested methods paragraph built only from what the export set or read. The record states that scaling is linear and that the viewer's gamma is not applied.
- **Record SHA-256 of each source file** (last step, Advanced mode, off by default) adds a checksum of each source file to the manifest.
- **Suggest representative images...** (Advanced mode) ranks the images in each group by closeness to the group's mean and ticks the top ones. An export made from the suggestion writes `selection.csv` and adds one sentence to the methods paragraph.

*Advice while you set up an export*
- Several visible channels in the same color; a visible channel that looks empty; a pixel size that was edited in QuPath; images with different pixel sizes in one batch.
- In **Panel / Montage**: cells drawn at different scales, and a fixed scale bar too short to see.
- The same image selected twice, and look-alike images (mirrored, rotated or with inverted contrast); at most 50 images are compared.
- **Journal figure rules** (Panel / Montage, Advanced mode): check the figure's width, height, text size and resolution against Nature, PLOS, eLife or values you type in (**Custom**). Each journal shows its guidelines link and the date its values were read.

*Preview*
- **Simulate color vision** shows the preview as seen with protanopia, deuteranopia or tritanopia. It changes only the preview.

*Drawing and layout*
- SVG output keeps the arrowheads of QuPath's arrow annotations.
- **Draw as text only** draws annotations of one class as their name, so a word can be placed on the image.
- **Show names** now draws object names.
- A Panel / Montage can draw one inset per cell (**Inset (zoom)** section, Layout step).

*Changes to existing output*
- Split-channel and split-stain files exported with a target DPI carried a scale bar with the wrong label (the label assumed the configured downsample instead of the one used). Fixed.
- **One Image Per Annotation** files are numbered from top to bottom and then left to right. Before, the numbering could change between runs, so the numbers can differ from earlier exports.
- **Show names** did nothing up to 1.5.1; an export with it ticked now shows names.
- The angles in older Fiber Analysis map files, which ran clockwise, are turned counterclockwise as they are read, so an exported angle map shows mirrored colors compared with one from 1.5.1. A fixed color range set on such a channel now applies to the turned angles.
- Exports with **Current Viewer Settings**, **Saved Preset** or **Global Matched** no longer overwrite each exported image's saved brightness, contrast and channel colors in the project. Up to 1.5.1, with **Add to Workflow** ticked (the default), these were replaced by the export's settings.
- With a target DPI, `export_info.txt` now gives the resolution actually used. Up to 1.5.1 its header gave the configured downsample.
- Switching from Simple to Advanced shows the **Split Channel Export** and **Split Stains** sections straight away. Up to 1.5.1 they appeared only after reopening the wizard.
- `panel_figure_info.txt` gives the caption font size in pixels, its real unit. Up to 1.5.1 it said "pt".
- **The image open in the viewer is exported as you see it.** Up to 1.5.1 every image was read from its saved data, so objects drawn since the last save were missing from the export of the open image, and the workflow step recorded for it was lost the next time that image was saved from the viewer. The wizard now takes an open image from the viewer. When that image has unsaved changes it asks first: **Save and export** saves it and exports it as you see it, **Export the saved copy** leaves out what changed since the last save, and **Cancel** exports nothing. With **Add to Workflow** the step is added to the open image and saved when you next save it. Images that are not open, and exports run from a script, are read from saved data as before, with no question.
- **The wizards no longer freeze QuPath while they read the project.** The guidelines panel, the image type filter of Panel / Montage, the panel layout estimates, the Raw channel list and the channel check before an export read the project images in the background; each fills in a moment after its step opens, and **Export** shows "Checking the channels of the selected images..." until the check is done.
- **Object Crops** writes fluorescence and other non-RGB crops, and reports crops that were not written. Up to 1.5.1, when the chosen format could not hold an image's crops (for example a 5-channel fluorescence image as PNG, or as TIFF), no file was written and the image was still counted as exported. With **TIFF**, each crop of such an image is now a `.tif` holding every channel at the image's bit depth, with the channel names and the pixel size. With PNG or JPEG the image is listed as failed before any crop is written, and the message says to choose TIFF; a copied script behaves the same way. The wizard's Object Crops step shows a warning under **Output Format** when the open image is not RGB and PNG or JPEG is chosen; it follows the open image only, so other images in the project are still judged one by one during the export. A crop that could not be read or written fails its image with the reason. Brightfield (RGB) crops are the same files as before.
- Panel recipes saved by 1.5.1 and earlier keep loading.

**v1.5.0** -- Readable text, one legend per panel, and legends for the objects drawn:
- **Text background** (**Outline**, **Box** or **Auto**, the default) applies to every piece of text on the image: scale bar, info label, panel label, legends and color scale bar. **Auto** reads the image under each block. It keeps the plain outline only where the text already reaches a 4.5:1 contrast (the WCAG level for normal text) on everything behind it, and adds a semi-transparent box everywhere else. **Text color** can be **Auto**: black on light areas, white on dark ones. Before, the info label and legends were always white, which was hard to read on pale H&E.
- **Show object class legend** adds a legend of what the overlay draws: one swatch per class, in the class color and drawn the way the objects are (outline, fill, line or point). The channel or stain legend can still be turned off on its own.
- A Panel / Montage draws its legends **once**, beside the grid, instead of in every cell (**Legend**: *Once, right of the panel*, the default; *Once, below the panel*; *Every cell*; *None*). If the cells' channels or color ranges differ, those parts stay on each cell and `panel_figure_info.txt` says so.
- Copied scripts draw this text with the same code as QuIET, pixel for pixel. They now also draw the channel/stain legend, which they used to leave out. Also fixed: a per-annotation script with a scale bar no longer fails on every image.
- `export_info.txt` and `panel_figure_info.txt` record the text and legend settings, so a figure can be made again from its record.

**v1.4.2** -- Panel / Montage and wizard fixes from a real figure run:
- A panel cell honors the recipe's annotation region: it shows the bounding box of the image's matching annotations instead of the whole image. Before, a Tissue-rectangle recipe gave whole slides shrunk to about 1/65 scale.
- **Add to Workflow** is shown in panel mode and is respected. Unticked, a panel export leaves the source images untouched; before, it always recorded a workflow step and saved every source image.
- **Global Matched** works in a panel recipe: ranges are matched over the panel's images, per kind of image. Before, each cell used its own default display.
- The output format is no longer switched to SVG by a render-mode change once you have picked a format, and the **Annotation Classes** box keeps your ticks when the page is laid out again.

**v1.4.1** -- Copied scripts work on the images you selected, and Global Matched keeps image types apart:
- **Copy Script**, **Save Script...** and the workflow-history script now list the images you selected and work on those, in that order, instead of on every image in the project. A pre-scan in the script (Global Matched display ranges, a shared map range) therefore covers the same images as the wizard. Emptying the list in the script brings back the old whole-project behavior.
- **Global Matched** matches each kind of image separately. Images with the same pixel type and channel names (for example 8-bit RGB brightfield, or 16-bit single-channel birefringence) share one range per channel, and each kind gets its own. Before, every image went into one histogram sized from the first image. A 16-bit image exported after an 8-bit one lost every value above 255.
- `export_info.txt` lists the matched range of each kind of image.

**v1.4.0** -- Map files placed where their grid belongs:
- A map file whose description has a `Placement:` line, as Fiber Analysis now writes, is placed on the image where that line says its grid sits, instead of being stretched over the whole image. Its edges no longer drift by up to one analysis window. Image pixels outside the grid stay uncovered. A map made for an image of a different size is skipped and named.
- Every map is drawn at the export's resolution. A map marked `nearest` keeps its blocky cells, and a `bilinear` one blends values between cell centers by the same rule as Fiber Analysis's own overlay.
- An angle channel (`axial=180` in the file) is blended as an angle and drawn from 0 to 180, and picking it selects the **Angle (cyclic)** colormap.
- A classifier's *Predicted class index* channel is drawn in each class's color, with a class legend.
- **Hide values at or below the minimum** leaves the background of a map transparent.
- When the selected images' maps were cut at different thresholds, QuIET says so before exporting.

**v1.3.1** -- Fixes found in a documentation review:
- Skipped images are named when an export ends, not only counted.
- `export_info.txt` writes a map's color range in full, with a decimal point in every language, and names the QuIET and QuPath versions, as do the generated scripts.
- A Panel / Montage records its map overlay and range in `panel_figure_info.txt`, and that file now gives the right QuIET version.
- Global Matched display ranges are recorded in `export_info.txt`.
- In Simple mode, the overlay source, its opacity and the map's color scale bar stay visible when the render mode needs them.
- Publication Advice updates as you tick and untick images.
- Raw export's channel list is filled in, so channels can be left out.

**v1.3.0** -- **Density / Map Overlay** can draw a map file per image (for example density or probability maps written by another program), found by a file pattern. Every map overlay, including QuPath's own density maps, can share one color range across images, and the color scale bar takes a title. See *Density / Map Overlay* under Rendered Image.

**v1.0.0** -- **Panel / Montage export** -- QuIET can now compose many images from your project into a single multi-panel figure. Choose your images, pick a single-image export recipe to apply to all of them, set the grid size, spacing, background color, and optional per-image captions, and QuIET writes one montage file. See the **Panel / Montage** section below.

**Export recipes** (v1.0.0) -- A recipe is the saved settings for how one image is exported. Any panel-mode recipe configuration can now be saved to a `.json` recipe file and reloaded later -- to repeat a panel export with identical settings, or to share the look of a figure with a collaborator. Look for the **Save recipe...** and **Load recipe...** buttons on the panel recipe step.

v1.0.0 was QuIET's first 1.x release, a maturity milestone for a major new feature; **no existing settings, menus, or exports changed** -- see *Migrating from v0.7.x to v1.0.0* below.

<details>
<summary><strong>Migrating from v0.7.x to v1.0.0</strong></summary>

v1.0.0 is a **fully backward-compatible** release. The version jump marks the arrival of the Panel / Montage export feature, not a breaking change.

- **Your preferences keep working.** All existing settings (export category, downsample, format, mask type, label templates, and so on) are preserved. Panel export adds new `quiet.panel.*` preferences; no existing preference key is renamed or removed.
- **Your projects are unaffected.** Panel export only reads images and metadata; it never modifies the QuPath project.
- **The existing flows are unchanged.** Rendered, Mask, Raw, Tiled, and Object Crops still run from the **Image Export...** menu item (renamed from "Export Images...") with the same 3-step wizard. Panel / Montage is added as a separate **Panel / Montage Export...** menu item with its own wizard.
- **Existing Groovy scripts still run.** Scripts generated by earlier QuIET versions are unaffected.

Install the v1.0.0 jar over the old one and restart QuPath.

</details>

---

<details>
<summary><h2>Publication-Quality Image Guidelines</h2></summary>

QuIET was developed in support of the community-developed checklists for publishing
images and image analyses
([Schmied et al., 2023, *Nature Methods*](https://doi.org/10.1038/s41592-023-01987-9)),
created by the [QUAREP-LiMi](https://quarep.org/) initiative. These checklists provide
consensus guidelines on image formatting, colors, annotation, and data availability
for microscopy publications.

QuIET's guidelines panel references specific checklist items from the
[QUAREP-LiMi WG12 interactive checklists](https://quarep-limi.github.io/WG12_checklists_for_image_publishing/intro.html),
organized into four categories:

- **Image Format** (ID-1 through ID-5): Cropping, borders, insets, phenotype range
- **Image Colors & Channels** (IC-1 through IC-9): Channel annotation, brightness/contrast, color-blind accessibility, grayscale panels, intensity calibration bars
- **Image Annotation** (IA-1 through IA-5): Scale bars, annotation explanation, legibility, data visibility, imaging details
- **Image Availability** (Avail-1 through Avail-3): Lossless sharing, public repositories, dedicated databases

Each guideline item in QuIET's panel shows its QUAREP checklist code (e.g., `[IC-6]`)
so users can cross-reference the full guidance at the WG12 website.

Inspiration for QuIET's approach to automated image quality guidance also comes from
Jan Brocher's [BioVoxxel Figure Tools](https://github.com/biovoxxel/BioVoxxel-Figure-Tools)
plugin for Fiji/ImageJ, which provides interactive tools for creating
publication-ready figure panels with colorblind-friendly LUT options and CDV
(color deficient vision) simulation.

QuIET integrates QUAREP-LiMi guidance at two levels:

**QUAREP Guidelines Panel (Step 2)** -- A context-sensitive panel shown alongside
the export configuration that scans your project images and provides proactive
recommendations based on the detected image types (brightfield, fluorescence,
multiplex). The panel displays relevant advice for each export category, including:

- Channel color analysis with colorblind-accessibility warnings
- Annotation/overlay color contrast recommendations
- Split-channel and display settings guidance for fluorescence
- Scale bar color and format recommendations
- Category-specific best practices (masks, tiled ML, raw, object crops)

**Publication Advice Dialog (Step 3)** -- A floating modeless dialog that checks
your specific export configuration against key QUAREP-LiMi recommendations:

- Missing scale bars on calibrated images
- Lossy JPEG compression for quantitative data
- Inconsistent display settings across compared images
- Red-green channel combinations that are not colorblind-accessible
- Multi-channel images without individual grayscale channel panels
- Missing pixel calibration for spatial reference
- Several visible channels drawn in the same color, so they cannot be told apart
- A visible channel that looks empty (judged on a reduced-size read of the image, not every pixel)
- A rendered batch whose images have different pixel sizes, so one downsample gives outputs at different microns per pixel (not shown when a target DPI is set)
- A pixel size that was edited in QuPath and differs from the one stored in the image file (check that it is the microscope's real pixel size)

The checks that look at the images (pixel size, channel colors, empty channels) read the first 50 selected images in the background; the button shows "(reading images...)" until they are done. When more than 50 images are selected, the advice says how many were checked. With **Global Matched**, the channel colors are judged as the export draws them: every image of one kind (same pixel type and channel names) in the colors of the first such image.

In Panel / Montage, the Scale section also warns, under its controls, when cells are drawn at different microns per figure pixel (more than 5 % from the median; the cells are named, with the reason: "Same scale in every cell" is off, or an image has no pixel size) and when a fixed scale bar length is under 5 % of the image width, with the length that would be about 15 %.

**Repeated images.** In a Rendered batch and in Panel / Montage, QuIET also checks the selected images for repeats and shows the result as advice; nothing is written into an image and no export is blocked. Two selected entries that open the same source file and the same region (the whole image) give a warning naming both. Different images that look alike give a lower-level note naming each pair and how they match: same orientation, mirrored, rotated by a quarter turn or 180 degrees, or with inverted contrast. The comparison uses a reduced-size read (at most 512 px on the long side) turned into a 32 x 32 brightness grid, and a difference hash (each cell brighter or darker than its right neighbor) compared over the eight rotations and mirror images and over inverted contrast. Images that are blank or nearly flat are skipped, so empty fields do not match each other. A flag is only something to look at: serial sections and fields from the same slide can legitimately look alike, and a rotation by an angle other than a quarter turn, or a repeated region inside one image, is not detected. At most 50 images are compared; when the selection is larger, the advice says so. In Panel / Montage with an object-crop recipe, the same-file warning is not given because each crop shows its own region.

Each advice item identifies the specific config section to fix (e.g., "-> Scale Bar
section"). When you navigate back to Step 2, those sections are highlighted with
colored borders matching the advice severity, so you can find and fix the issue
without memorizing the advice.

All checks are advisory -- QuIET will never block an export, but helps researchers
produce clearer, more reproducible microscopy figures.

</details>

---

## Export Categories

<details>
<summary><h3>Rendered Image</h3></summary>

Produce **publication-ready figures** -- the image as it looks in QuPath, with your annotations, classifier results, or density map composited on top. Add a scale bar, panel letter (A, B, C...), per-image info stamp, and split multi-channel fluorescence into individual + merged panels in one batch. This is the export you want for papers, posters, slide decks, and figures shared for review.

![Rendered export configuration: Image Settings and Split Channel Export open beside the QUAREP-LiMi guidelines panel](documentation/images/RenderedImageExport.png)

| Option | Description |
|--------|-------------|
| **None** (default) | Export the base image with no overlay source; objects, scale bar and labels can still be added. The **Render Mode** dropdown is ringed in blue until you open it, as a reminder that this is where overlays are chosen |
| **Classifier Overlay** | Render a pixel classifier's output on top of the image at configurable opacity |
| **Object Overlay** | Render annotation and/or detection objects with fill and outline options; arrows keep their heads, object names can be shown, and one class of annotations can be drawn as words (see *Arrows and Words on the Image*) |
| **Density / Map Overlay** | Color a map with a colormap (Viridis, Magma, etc.) and draw it over the image: a density map saved in the project, or a map file per image written by another tool (density, probability or measurement maps). One color range can be shared by every image (see below) |
| **Export Region** | Export the whole image or one image per annotation (see below) |
| **Overlay Opacity** | How much a classifier or map overlay covers the image, 0 to 1 (default 0.5) |
| **Display Settings** | Control brightness/contrast, channel visibility, and LUTs applied to the base image (see below) |
| **Scale Bar** | Optionally burn a scale bar into the exported image with configurable position and color (see below) |
| **Color Scale Bar** | For map overlays, optionally burn a color-mapped legend with its value labels and a title (see below) |
| **Panel Label** | Optionally add a letter label (A, B, C...) for multi-panel publication figures (see below) |
| **Info Label** | Optionally add a per-image metadata text stamp with template placeholders (see below) |
| **Split Channels** | Export multi-channel images as individual channel panels plus a merged panel, with optional grayscale/pseudocolor rendering, channel border colors, and a channel/stain legend swatch (see below) |
| **Downsample** | Resolution factor (1x = full resolution, 4x = quarter, etc.) |
| **Format** | PNG, TIFF, JPEG, OME-TIFF, OME-TIFF Pyramid, SVG |

**Preview Current Image** renders the open image with the current settings in a separate window. While that window is open it updates as you change any setting -- scale bar, panel and info labels, color legend, display settings, overlays -- usually within a second, so you can place and size labels without clicking Preview again. A line under the image says *Updating...* while it redraws. The preview of a split-channel export shows the first visible channel; the preview of an annotation-region export shows the first matching annotation.

**Simulate color vision** (a choice above the preview image) shows the preview as a viewer with protanopia (no red cones), deuteranopia (no green cones) or tritanopia (no blue cones) would see it; the default is Normal, and each new preview window opens on Normal. While a simulation is on, a line under the image says so. It changes only the picture in the preview window: exported images, the generated script and the export record are never simulated. The simulation applies the full-severity matrices of Machado, Oliveira and Fernandes (2009) to linear RGB (the sRGB values are linearized first and re-encoded after), so it is an approximation of one published model, not a clinical test, and it cannot show how a particular viewer sees. Use it as a quick check that channels you color differently stay apart; for a figure with several channels, magenta/green or other color-blind-safe pairs are still the safer choice.

<details>
<summary><b>Density / Map Overlay</b></summary>

Draws a map of values over each image, in color. With **Render Mode** (in **Image Settings**) set to **Density / Map Overlay**, the **Overlay Source** and **Color Scale Bar** sections appear, in Simple mode too.

![The Configure Export screen in Simple mode for a map overlay: Render Mode set to Density / Map Overlay with Overlay Opacity 1.00; Overlay Source with Map Source set to Map file per image, the Fiber Analysis density-map pattern in Map File and the Check result below it (574 x 429, 11 channels, float32), Map Channel set to Signal density (no threshold), Colormap/LUT Viridis, Color Range Shared with Percentiles 1 to 99, Hide values at or below the minimum unticked; Color Scale Bar ticked, in the upper right, with the title filled in from the channel as Signal density (no threshold) (fraction of full scale)](documentation/images/map-overlay-settings.png)

| Map Source | What it reads |
|------------|---------------|
| **Project density map** | A density map saved in the project (**Analyze > Density maps > Create density map...**), computed from each image's objects. QuIET draws its first channel. A density map carries no unit, so type one into the color scale bar **Title** if you want it shown. |
| **Map file per image** | One image file per project image, holding the values to color: a density map, a probability map, a measurement map, or any OME-TIFF of decimal (floating-point) values. QuIET does not need to know which program wrote it. The development version of Fiber Analysis writes such maps; no Fiber Analysis release does yet. |

The controls, in screen order:

| Control | Default | What it does |
|---------|---------|--------------|
| **Map Source** | Project density map | Where the map comes from (above) |
| **Density Map** | -- | Which saved density map (Project density map only) |
| **Map File** and **Check** | blank | The file pattern (below). **Check** finds the open image's map file |
| **Map Channel** | the first channel | The channel to color, chosen by name |
| **Colormap/LUT** | Viridis | The colors from low to high. Viridis, Magma, Plasma and Inferno change evenly in brightness and stay readable with common color blindness |
| **Color Range** | Each image: its own min to max | How values are given colors (see *Color range*) |
| **Min / Max** | 0 / 1 | The values given the first and last color (Fixed only). Max must be greater than Min |
| **Percentiles** | 1 / 99 | Which pooled values set the range (Shared only); 0 to 100 in steps of 0.5, the upper greater than the lower |
| **Hide values at or below the minimum** | off | Leaves values at or below the range's lower end uncovered instead of giving them the first color, so the image shows through. A background of exactly 0 with a minimum of 0 is the usual case |
| **Overlay Opacity** (in Image Settings) | 0.5 | How much the map covers the image (see *Comparing colors between images*) |

**Finding each image's map file.** The **Map File** box takes a file path with placeholders in braces, which QuIET fills in for each image:

| Placeholder | Becomes | For `slide 1.ome.tif` in a project at `D:/study` |
|-------------|---------|------------------------------------------------|
| `{project}` | The project folder | `D:/study` |
| `{imageDir}` | The folder holding the image file | the image's own folder |
| `{image}` | The image name in the project | `slide 1.ome.tif` |
| `{imageBase}` | The image name without its last extension (QuPath's rule, which treats `.ome.tif` as one extension) | `slide 1` |
| `{imageSafe}` | The image name with each run of `\ / : * ? " < >`, `\|` or white space replaced by `_`, and trailing dots removed. The extension stays | `slide_1.ome.tif` |

Add `:N` to cut a placeholder to N characters: `{imageSafe:5}` gives `slide`. A path that does not start at a drive or at `/` is looked up inside the project folder. In the file name (not in folder names), `*` stands for any run of characters and `?` for any one character. Exactly one file must match; when none or more than one does, that image counts as having no map file.

The **Map File** box offers four examples:

| Pattern | Use it when |
|---------|-------------|
| `{imageDir}/{imageBase}_map.ome.tif` | The maps sit next to the images: `slide1.svs` has `slide1_map.ome.tif` |
| `{project}/maps/{imageSafe}.ome.tif` | The maps are in a `maps` folder inside the project |
| `{project}/fiber-analysis/density-maps/{imageSafe}_density.ome.tif` | Fiber Analysis density maps (development version): `slide_1.ome.tif_density.ome.tif`. Maps made before 2026-10-26 had the name cut to 60 characters; for those, use `{imageSafe:60}` |
| `{project}/fiber-analysis/classifier-maps/{imageSafe}_*.ome.tif` | Fiber Analysis window-classifier maps, while one classifier has been applied to each image. With two, `*` matches both files: replace it with the model's part of the file name |

**Check** finds the open image's map file and reports it under the box, for example `Open image: slide_1.ome.tif_density.ome.tif (574 x 429, 11 channels, float32)`, then fills **Map Channel** with the file's channel names. The same channel name is used for every image. Two kinds of channel are drawn differently, and a note under **Map Channel** says when one is picked:

- **An angle**, marked `axial=180` in the map file (Fiber Analysis marks *Mean angle (deg)* this way). Orientations of 1 and 179 degrees are 2 degrees apart, so the channel is blended as an angle and colored from 0 to 180 unless **Color Range** is **Fixed**: a per-image or percentile range would turn the color wheel between images. Picking the channel selects **Fixed**, 0 to 180, and the **Angle (cyclic)** colormap when one is installed (Fiber Analysis installs it). Fiber Analysis measures angles counterclockwise from horizontal. Its older maps held them clockwise, so QuIET turns those as it reads them (a stored 150 is drawn as 30), and old and new maps of the same tissue get the same colors. An angle map exported with QuIET 1.5.1 or earlier shows the clockwise colors.
- **A class index**, a channel named *... class index* in a map that also holds one `P(<class>)` channel per class, as a Fiber Analysis window classifier writes. Each whole number is drawn in that class's QuPath color. A NaN (the model abstained), or a number that names no class, is left uncovered. The channel is never blended, and the color scale bar becomes a legend of the classes.

**Where the map is drawn.** A map file can say where it belongs. When its image description has a line such as

```
Placement: source_width=16952; source_height=18225; source_pixel_um=0.1732; cell_px=36; window_px=144; x0=54; y0=54; grid=467x503; render=bilinear
```

each map pixel is one cell of a grid on the image: pixel (i, j) covers image pixels `x0 + i*cell_px` to `x0 + (i+1)*cell_px` across, and the same down. The grid can stop short of the image's edges: in this Fiber Analysis map it starts 54 pixels in from the top-left corner and ends 86 pixels short of the right edge and 63 short of the bottom. Image pixels outside the grid have no value and stay uncovered. If `source_width` and `source_height` are not exactly the image's size, the map was made for another image, and the image is skipped. A map without a `Placement:` line must cover the whole image, its top-left corner at the image's top-left, and QuIET stretches it to the image's width and height. A map of a different shape is stretched anyway (the log warns when the shapes differ by more than 2%), and a map made for a crop of the image lands in the wrong place.

**How the map is drawn.** Every exported pixel takes its value from the map at that pixel's center, so a map is exact at any downsample. With `render=nearest` each cell is filled with its value, and coarse cells stay blocky. With `render=bilinear`, and for every map without a `Placement:` line, values are blended between the four nearest cell centers before coloring. Cells with no value are left out of the blend and the other weights scaled up, and beyond the outermost centers the edge value continues. Fiber Analysis's own overlay computes its values the same way. Pixels with no value (NaN), such as glass outside the tissue, are transparent. Values outside the color range, infinities included, take the end colors. A map too large to read with all its channels at once (over 128 MB) is read in strips of rows, so an 11-channel full-resolution map never has to be in memory whole.

**Color range.** This decides which value gets which color, and so whether colors can be compared between images:

| Color Range | Effect |
|-------------|--------|
| **Each image: its own min to max** (default, and how earlier versions drew every density map) | Every image, or annotation region, is stretched to the minimum and maximum of the map cells under it. The same color then means different values in different images, so do not use it to compare images. |
| **Fixed: the same values for every image** | The **Min / Max** you enter, for every image. Use it when the map's values have a known scale, or to repeat an earlier export. |
| **Shared: percentiles of all exported images** | Before exporting, QuIET reads the map of every selected image and takes the two **Percentiles** of their values. With 1 to 99, the lowest and highest 1% of values take the end colors, so a few extreme pixels do not stretch the scale. Every image is drawn on that one range. |

*How the Shared range is computed.* The values are a sample. Each image's map is read over the whole image (in an annotation-region export too), at the export downsample or coarser, and never larger than 4096 pixels on its longest side. Each image then adds at most 2,000,000 / *N* of its values (for *N* images, and at least 10,000), thinned evenly, so each image counts about equally however large it is. Percentiles interpolate between sorted values, as NumPy's `percentile` does by default. Nothing random is involved, so the same images and settings give the same range; changing the selected images, or the downsample for images smaller than 4096 pixels times the downsample, changes it. 0 to 100 gives the minimum and maximum of the sample, so a few full-resolution pixels can still fall outside. The preview computes its range from the open image alone, so its color scale bar can differ from the export's.

**Comparing colors between images.** A shared or fixed range makes one color stand for one value. What you see, though, is the map blended with the image under it at **Overlay Opacity** (default 0.5), while the color scale bar is drawn fully opaque. To compare values by color, set **Overlay Opacity** to 1.

![Preview of a liver section with its Fiber Analysis signal density map at Overlay Opacity 1, colored with Viridis on the 1 to 99 percentile range: dense collagen bundles in yellow, sparse tissue in teal and blue, and the background in dark purple. A color scale bar in the upper right runs from 0.03 to 0.12 with the title Signal density (fraction of full scale) beneath it, and a 250 µm scale bar sits in the lower right](documentation/images/map-overlay-preview.png)

**What is recorded.** `export_info.txt` beside the images holds a *Map Overlay* block; for a Panel / Montage the same block is in `panel_figure_info.txt`. Fixed and shared ranges are written in full, with a decimal point whatever your system's language, so they can be pasted into a script. With **Each image** the block says so but holds no numbers: the color scale bar on each image shows them. From a real export:

```
Map Overlay
-----------
Source: map file per image, pattern ../maps/{imageSafe}_density.ome.tif
Channel: Signal density
Color map: Viridis
Color range: 0.02010050229728222 to 0.6000000238418579, the 0 to 100 percentile of the values of all exported images
Overlay opacity: 1
Values outside the range take the end colors; pixels with no value are transparent.
```

**Images without a map.** Before the export starts, QuIET looks for every selected image's map file. If some have none, a **QuIET - Missing Map Files** window lists them (`1 of 4 selected images have no map file and will be skipped: ... Continue?`). If you go on, those images are skipped, never exported without their overlay, and named again in **QuIET - Some Images Skipped** when the export ends. If none of the selected images has a map file, the export does not start. An image whose map was made for an image of another size, or lacks the chosen channel, is skipped when the export reaches it and named in the same window.

**Maps cut at different thresholds.** A map file can record the threshold its values were cut at, in a line such as `Threshold: Otsu 0.07800 | Otsu pooled over 1 image(s), ... | settings 7a3ec246 at 0.1732 um/px` (Fiber Analysis writes one). When the selected images' maps record different cuts, different settings, or pixel sizes more than 2% apart, their values do not measure the same thing. **QuIET - Maps Not Comparable** then lists each group of images and asks whether to go on. How each cut was obtained does not matter; maps without the line are left out of the comparison.

**Generated script.** The Groovy script finds the files with the same pattern and reads the same channel. For a shared range it scans the images you selected before exporting. It prints `Map range for all images: <min> to <max>`, then `SKIP: <reason>` for each image without a map, and ends with a line such as `Export complete: 3 succeeded, 0 failed, 1 skipped (no usable map)`. It places, blends and colors each map as QuIET does, so its images match QuIET's pixel for pixel. If you edit the script's image list, it computes its own shared range from the images it then lists. To repeat an earlier export exactly, set the range by hand, with the numbers from that export's `export_info.txt`:

```groovy
def mapRangeMode = "FIXED"
def mapRangeMin = 0.02010050229728222d
def mapRangeMax = 0.6000000238418579d
```

The other map settings in the script are `mapSource`, `densityMapName`, `mapFilePattern`, `mapChannel`, `mapLowPercentile`, `mapHighPercentile`, `mapHideAtOrBelowMin`, `colorScaleBarTitle` and `overlayOpacity`.

#### If Check reports a problem

| Under Map File | Cause | Fix |
|----------------|-------|-----|
| `Open image: no map file <path>` | No file at that path. Often `{imageBase}` was used where the program kept the extension in the name | Compare the path shown with the real file name. Switch between `{imageBase}` and `{imageSafe}`, or add `:60` |
| `Open image: 2 map files match <path> ...; make the pattern more specific` | A wildcard matched several files | Replace `*` with the part of the name that tells the files apart |
| `Open image: unknown token {imagename}; use {project}, {imageDir}, {image}, {imageBase} or {imageSafe}` | A misspelled placeholder; they are case-sensitive | Use the exact spelling |
| `Open image: wildcards are allowed only in the file name, not in folders: ...` | A `*` or `?` in a folder name | Write the folder name in full |
| `Open an image to check which file the pattern finds.` | No image is open | Open a project image, then **Check** |

An image whose map lacks the chosen channel is skipped with `the map has no channel '<name>' (it has ...)`: that map was written with different channel names. An image whose map was made for another image is skipped with `<map file>: the map was made for a 16952 x 18225 image but this image is 16952 x 18224`.

</details>

<details>
<summary><b>Display Settings</b></summary>

By default, rendered exports apply per-image brightness/contrast and channel visibility settings -- so fluorescence images look like they do in the QuPath viewer instead of appearing as raw pixel data.

| Mode | Description |
|------|-------------|
| **Per-Image Saved Settings** (default) | Each image uses its own saved display settings from the QuPath project. If you used "Apply to similar images" in the B&C dialog, all images will already share the same settings. Changes made in Brightness & Contrast reach the export only after the image is saved (**File > Save**); to export exactly what is on screen without saving, use **Current Viewer Settings**. |
| **Current Viewer Settings** | Captures the display settings from the currently open image and applies them uniformly to all exported images. Requires an image to be open. |
| **Saved Preset** | Loads a named B&C preset saved in the project (via the Brightness & Contrast dialog's save button) and applies it to all images. |
| **Global Matched (batch)** | Before exporting, reads every image being exported at 1/32 size and sets one display minimum and maximum per channel for each kind of image, leaving out **Saturation (%)** of the values at each end (default 0.1, up to 5). A kind is a pixel type plus channel names, so 8-bit RGB images and 16-bit single-channel images in one export each get their own ranges. Within a kind, the same pixel value then looks the same in every image, so use it for images readers will compare. Channel colors come from the first image of each kind. The generated script lists the selected images and matches them the same way. |
| **Raw (No Adjustments)** | Exports raw pixel data with no display transforms. This was the only behavior prior to v0.2.1. |

`export_info.txt` records the minimum and maximum used for each channel with **Current Viewer Settings**, **Saved Preset** and **Global Matched**. With **Per-Image Saved Settings** it says that each image used its own, and `export_manifest.csv` beside it lists the minimum and maximum each image was actually exported with (see *Metadata Sidecar Files*). A generated script reads the saved settings again when it runs, so prefer Global Matched or Current Viewer Settings for a figure you will publish.

**Scaling.** In every mode except Raw, each channel's display minimum to maximum is mapped linearly to the output. QuIET does not apply gamma: if QuPath's viewer gamma (*Preferences > Viewer > Gamma*) is not 1, the viewer showed something the export does not, and `export_info.txt` and `export_manifest.csv` say so.

</details>

<details>
<summary><b>Annotation Region Export</b></summary>

Instead of exporting the whole image, you can export individual annotation regions as separate cropped panels -- ideal for publication figures showing specific tissue features.

| Option | Values |
|--------|--------|
| **Export Region** | Whole Image (default), One Image Per Annotation |
| **Padding (pixels)** | Pixel padding around each annotation's bounding box (default: 0) |

When **One Image Per Annotation** is selected, each annotation's bounding box is exported as a separate image file, with all overlays (classifier, objects, density map, scale bar, panel label) applied to the cropped region. Padding is clamped to image bounds. Files are named `<image>_<Class>_<n>`, numbered within each class from top to bottom and then left to right, so the same annotations always get the same names; a generated script numbers them the same way.

</details>

<details>
<summary><b>Scale Bar</b></summary>

Rendered exports can optionally include a burned-in scale bar with text label. The scale bar automatically picks a "nice" length (e.g., 50 µm, 200 µm, 1 mm) targeting roughly 15% of the image width, and formats the label with appropriate units.

| Option | Values |
|--------|--------|
| **Show scale bar** | Enable/disable (default: off) |
| **Position** | Lower Right (default), Lower Left, Upper Right, Upper Left |
| **Color** | Any hex color via color picker -- **smart default** auto-detected from project images (black for brightfield, white for fluorescence). Drawn with a luminance-based contrast outline for visibility on any background. |
| **Font size** | Auto (computed from image dimensions) or explicit size in points |
| **Bold text** | Enable/disable (default: on) |
| **Background box** | Always draw a semi-transparent contrasting box behind the scale bar and label (default: off). Off, the scale bar follows **Text background** (see *Readable Text and Legends*). Recommended for highly multiplexed fluorescence images where the scale bar may overlap bright signal regions. |

The scale bar color is auto-detected from your project's images when the wizard opens for the first time: brightfield-dominant projects default to black (for contrast against white tissue backgrounds), and fluorescence projects default to white (for contrast against dark backgrounds). A hint label below the color picker reminds you to choose high contrast with the image background.

The scale bar requires pixel calibration in the image metadata. If an image has no calibration, the scale bar is skipped with a warning.

> **Note:** Scale bars are only available for rendered exports. Mask, raw, and tiled exports preserve exact pixel values and must not be modified.

</details>

<details>
<summary><b>Color Scale Bar</b></summary>

For map overlays, a color-mapped legend can be burned in showing the value range with five value labels and a gradient swatch matching the selected colormap.

| Option | Values |
|--------|--------|
| **Show color scale bar** | Enable/disable (default: off) |
| **Position** | Lower Right (default), Lower Left, Upper Right, Upper Left |
| **Title** | Text drawn under the bar (above it when the bar is in a lower corner), such as the measurement and its unit; blank for none. With **Map file per image**, picking a **Map Channel** fills it in from the channel name, plus the channel's unit when the map file records one (`Signal density (no threshold)` with unit `fraction of full scale` becomes `Signal density (no threshold) (fraction of full scale)`). A title you typed yourself is kept. |
| **Font size** | Auto (computed from image dimensions) or explicit size in points |
| **Bold text** | Enable/disable (default: on) |

The five labels are the range's minimum, quartiles and maximum, rounded to 2 decimals (values below 0.01 in scientific notation). With a fixed or shared range, pixels beyond either end take the end color, so the top label means "this value or more". The color scale bar is only available with Render Mode **Density / Map Overlay**.

For tools that write map files, QuIET reads these from the TIFF's image description (classic TIFF or BigTIFF):

- a channel's unit, from a row `[index] name=...; unit=...`;
- an angle channel, from `; axial=P` on its row (P is the period, 180 for an orientation in degrees); angles are drawn as written, except in older Fiber Analysis maps (see *An angle* above);
- where the grid sits, from a `Placement:` line (see *Where the map is drawn*);
- the threshold, from a `Threshold:` line (see *Maps cut at different thresholds*).

A channel named *... class index* is drawn in class colors when the map also has `P(<class>)` channels, whose names give the classes in channel order.

</details>

<details>
<summary><b>Panel Labels</b></summary>

Add automatic letter labels (A, B, C, ...) to exported images for multi-panel publication figures.

| Option | Values |
|--------|--------|
| **Show panel label** | Enable/disable (default: off) |
| **Label text** | Fixed text (e.g., "A") or leave blank for auto-increment (A, B, C... per image in batch) |
| **Position** | Upper Left (default), Upper Right, Lower Left, Lower Right |
| **Font size** | Auto (computed from image dimensions) or explicit size in points |
| **Bold text** | Enable/disable (default: on) |

Panel labels follow **Text background** and **Text color** (see *Readable Text and Legends*). In batch export with auto-increment, the first image receives "A", the second "B", and so on (extending to "AA", "AB"... after "Z").

</details>

<details>
<summary><b>Info Label</b></summary>

Add a per-image metadata text stamp to exported images. The template is resolved per-image at export time, so each image gets its own metadata values.

| Option | Values |
|--------|--------|
| **Show info label** | Enable/disable (default: off) |
| **Template** | Text with `{placeholder}` tokens (see below) |
| **Position** | Lower Left (default), Lower Right, Upper Left, Upper Right |
| **Font size** | Auto (computed from image dimensions) or explicit size in points |
| **Bold text** | Enable/disable (default: off) |

**Available placeholders:**

| Placeholder | Resolves to |
|-------------|-------------|
| `{imageName}` | The project image entry name |
| `{pixelSize}` | Pixel calibration (e.g., "0.500 µm/px") or "uncalibrated" |
| `{date}` | Current date (YYYY-MM-DD) |
| `{time}` | Current time (HH:MM) |
| `{classifier}` | Classifier name (empty if no classifier overlay selected) |
| `{width}` | Image width in pixels |
| `{height}` | Image height in pixels |

A **live preview** below the template field resolves the template against the currently open image and warns about empty or unrecognized placeholders. An inline placeholder reference is always visible (not hidden behind a tooltip).

</details>

<details>
<summary><b>Arrows and Words on the Image</b></summary>

**Arrows.** An arrow drawn with QuPath's arrow tools (the arrow choices under the line tool) is exported with its head or heads, in the annotation's color, as QuPath draws it: a triangle six times the annotation line thickness wide, at the start, the end or both ends. This holds for PNG, TIFF and JPEG output, for a Panel / Montage cell, for the generated script (which paints with QuPath's own object painter), and for SVG, where each head is a filled vector path of its own beside the line (named `<class>_<id>_arrowhead`). Include annotations under **Object Overlay** to draw them. Only straight arrows have heads; QuPath gives none to polylines either.

**A word placed on the image.** Annotations of one class can be drawn as their name only, with no outline. To write "Tumor" next to a structure, draw a point (or any small annotation) where the word should go, give it a class kept for labels (for example a class named *Label*), and type the word as the annotation's name. Then, in **Object Overlays** (Advanced mode), set:

| Option | Values |
|--------|--------|
| **Draw as text only** | The class whose annotations are drawn as text; **(none)** (default) draws every annotation as before |
| **Text size** | Font size in pixels, for this text and for **Show names**; Auto uses the info label's size for the image |

Each name is centered on the middle of its annotation's bounding box and moved inward if it would cross the image edge. The text follows **Text background** and **Text color** (see *Readable Text and Legends*), so on a busy area it gets a box. Annotations of that class without a name are left out, and the class gets no row in the object legend. The text is drawn whether or not annotations are included, on every image of a batch where such annotations exist, in each Panel / Montage cell, as real text in SVG, and by the generated script (a copy of QuIET's drawing code, checked by a test). `export_info.txt` records the class and size. With **Export Region** set to one image per annotation, untick the label class in the region's class list, or each word becomes an exported region of its own.

**Names with their objects.** **Show names** (Object Overlays, Advanced mode, off by default) draws each drawn object's name, as set in QuPath (not its class), centered just above the object's bounding box; the object keeps its outline. Detection names are drawn only at full resolution (downsample 1), as QuPath's viewer shows them only when zoomed in, so a downsampled export of thousands of named cells is not buried in text. The names follow **Text background**, **Text color** and **Text size**, are real text in SVG, appear in Panel / Montage cells, and are drawn by the generated script. Annotations drawn as text only are not named twice. Up to version 1.5.1 this checkbox changed nothing in the exported image; an export with it ticked now shows the names.

</details>

<details>
<summary><b>Readable Text and Legends</b></summary>

One setting decides how every piece of text on the image is kept readable: the scale bar label, info label, panel label, channel and object legend, and the color scale bar's labels and title.

| Option | Values |
|--------|--------|
| **Text background** | **Auto** (default): for each block of text, QuIET reads the image under it. Where the outlined text reaches a 4.5:1 contrast (the WCAG level for normal text) on all of that area, it keeps the plain outline; elsewhere it draws a box at 65% opacity in the contrasting color behind the block. On H&E, where dark nuclei sit under most labels, that usually means a box; on a dark image with no bright structure under the text, the outline. **Box**: always the box. **Outline**: a 1-pixel outline only, as before v1.5.0. |
| **Text color** | **Auto** (default): black where the area under the block is light, white where it is dark (the switch is at a mean relative luminance of 0.179, where black and white contrast equally). Untick Auto to pick one color. The scale bar keeps its own color. |
| **Show channel/stain legend** | The image's channels in their display colors, or a brightfield image's stains. For brightfield it is often better off: the stain colors can be mistaken for overlay colors. |
| **Show object class legend** | One row per class of object drawn on the image, annotations first, in the class color. The swatch is drawn the way the objects are: an outline, a filled square, a line for line and polyline objects, a dot for points. Unclassified objects are listed as *Annotations* or *Detections*. Only objects drawn in the exported region are listed. |
| **Legend position** | Corner of the channel and object legend, which share one block (default: Upper Left). With split channels on, the split-channel legend corner is used. |

With a box, the swatch edges take the text color, so a white swatch still shows on a light box. A box is clamped to the image.

The settings are written to `export_info.txt` under *Text and Legends*, and to the generated script, whose drawing code is a copy of QuIET's (a test checks both draw the same pixels).

</details>

<details>
<summary><b>Split Channels & Channel Legend</b></summary>

For multi-channel fluorescence images, the rendered export can emit one panel per channel plus a merged panel, which is the standard publication layout for multiplex data.

| Option | Values |
|--------|--------|
| **Split channels (individual + merge)** | Enable/disable. When on, each exported image produces one file per visible channel plus a merged file. |
| **Individual channels as grayscale** | Render each channel panel as grayscale (best intensity contrast for quantitative comparison). The channel's display minimum maps to black and its maximum to white, exactly as in the viewer's grayscale mode. |
| **Individual channels in pseudocolor** | Render each channel panel in its LUT color, with its display minimum and maximum, so it looks as it does in the viewer with only that channel on (helps readers identify channels across multi-panel figures). |
| **Color border on channel panels** | Draw a colored border around each channel panel matching that channel's LUT color. |
| **Channel color legend** | Draw a small colored rectangle with the channel name on each individual channel panel, so the channel is identifiable even in grayscale. |
| **Show channel/stain legend** | Draw a full channel/stain legend on the exported image (available for all rendered exports, not only split-channel). It lists the visible channels in their display colors. In a split-channel export the merged file gets the full legend and each channel file gets its own swatch. |

</details>

<details>
<summary><b>Split Stains (Color Deconvolution)</b></summary>

The brightfield equivalent of split channels. On a brightfield image with color-deconvolution stains set (Analyze -> *Estimate stain vectors* / *Set color deconvolution stains*), QuIET can write each deconvolved stain as its own image file: `imageName_Stain1_Hematoxylin.ext`, `imageName_Stain2_Eosin.ext`, and so on. Built on QuPath's `TransformedServerBuilder.deconvolveStains()`.

| Option | Values |
|--------|--------|
| **Split stains (color deconvolution)** | Enable/disable. When on, each exported image produces one file per stain (residual optional). |
| **Include residual stain** | Off by default. Turn on to also export the residual channel for QC of the stain estimation. |
| **Individual stains as grayscale** | Render each stain panel as grayscale (default, recommended for publications) or its stain pseudocolor. |
| **Color border on stain panels** | Draw a colored border around each stain panel matching that stain's pseudocolor. |
| **Stain color legend swatch** | Draw a small colored rectangle plus the stain name in the upper-left corner of each per-stain panel. |

**Mutually exclusive with Split channels.** Requires brightfield image type and stains set; images without stains are skipped with a warning. Settings are persisted under `quiet.rendered.splitStains*`.

</details>

</details>

<details>
<summary><h3>Label / Mask</h3></summary>

Generate **segmentation masks paired with your images** -- the ground-truth label files needed to train or evaluate segmentation models, or to review which objects QuPath has detected. Choose binary foreground/background, integer class labels, per-object instance IDs, class-colored overlays, or one binary channel per class. Masks are rendered exactly from your annotation geometry (no JPEG, no resampling artifacts), so label values stay precise at any resolution. (Built on QuPath's `LabeledImageServer`.)

| Mask Type | Description |
|-----------|-------------|
| **Binary** | Single-class foreground/background (label 0 and 1) |
| **Grayscale Labels** | Integer label per classification (1, 2, 3, ...) with optional grayscale LUT |
| **Class-Colored** | RGB mask using each class's color |
| **Instance IDs** | Unique integer per object instance (16-bit), with optional label shuffling for visual clarity |
| **Multi-Channel** | One binary channel per classification |

Additional mask options:

- **Object source** -- Annotations, Detections, or Cells
- **Background label** -- Configurable background value (default 0)
- **Boundary labels** -- Enable boundary erosion with configurable label value and line thickness
- **Classification filter** -- Select/deselect which classifications to include
- **Skip images without selected classes** -- Skip exporting images that contain no objects matching any of the selected classifications. Avoids a pile of empty masks when only some images in the project have the relevant classes.
- **Format** -- PNG, TIFF, OME-TIFF, OME-TIFF Pyramid (no JPEG -- lossy compression destroys label values)

> **Note:** JPEG is intentionally excluded from mask format options because lossy compression alters pixel values, which would corrupt the integer label encoding. Masks are rendered from vector geometries at the requested downsample, so label values are always exact regardless of resolution.

</details>

<details>
<summary><h3>Raw Pixel Data</h3></summary>

Export the **underlying image pixels** -- no overlays, no brightness/contrast adjustment, no scale bar burned in -- at full resolution or downsampled. Use this when a downstream tool (an ML pipeline, a different analysis package, an archive) needs the original pixel values, optionally cropped to annotations or restricted to specific channels. Multi-resolution OME-TIFF Pyramid output is supported for very large regions.

| Option | Description |
|--------|-------------|
| **Region type** | Whole image, selected annotations, or all annotations |
| **Annotation padding** | Add pixel padding around annotation bounding boxes (clamped to image bounds) |
| **Channel Selection** | Untick channels to leave them out (Advanced mode). The list shows the open image's channels, or the first project image's if none is open. Leaving a channel out of an RGB image writes the kept channels as 32-bit values (QuPath's channel extraction), with the same numbers |
| **OME-TIFF Pyramid** | Multi-resolution pyramidal output with configurable levels, tile size, and compression |
| **Downsample** | Resolution factor |
| **Format** | PNG, TIFF, JPEG, OME-TIFF, OME-TIFF Pyramid |

> **Note:** OME-TIFF Pyramid export uses `OMEPyramidWriter` from `qupath-extension-bioformats`. If that extension is not installed, QuIET falls back to flat OME-TIFF via `ImageWriterTools`.

</details>

<details>
<summary><h3>Tiled Export (ML Training)</h3></summary>

Generate **fixed-size image + label tile pairs** ready to feed into deep-learning training pipelines like StarDist, CellPose, or HoVer-Net. Pick a tile size, overlap, and resolution, optionally restrict tiles to annotated regions, and QuIET emits matched image and mask tiles (plus optional per-tile GeoJSON) -- replacing the custom tiling script you'd otherwise write against QuPath's `TileExporter` API.

| Option | Description |
|--------|-------------|
| **Tile size** | Width and height in pixels (e.g., 256, 512, 1024) |
| **Overlap** | Pixel overlap between adjacent tiles |
| **Downsample** | Resolution factor for tile extraction |
| **Image format** | Output format for image tiles |
| **Generate label mask tiles** | Optionally write a label mask tile alongside each image tile |
| **Label mask type** | Binary, Grayscale Labels, Instance, Colored, or Multi-Channel |
| **Parent Objects** | Restrict tiles to annotation regions, TMA cores, or export all |
| **Annotated tiles only** | Skip tiles that contain no annotated objects |
| **Export GeoJSON per tile** | Export object geometries for each tile |

</details>

<details>
<summary><h3>Object Crops (Classification Training)</h3></summary>

Export **one small image per detected object**, organized by class, for training a per-object classifier (cell types, detection-quality filters, mitosis classifiers, etc.). Pick a fixed crop size around each cell or detection centroid, choose how classes should be encoded (subdirectory per class, or filename prefix), and QuIET produces a directory tree that drops directly into PyTorch / TensorFlow `ImageFolder`-style loaders.

| Option | Description |
|--------|-------------|
| **Object type** | Detections, Cells, Annotations, or All (Detections + Cells) |
| **Crop size** | Fixed output size in pixels (e.g., 64x64) |
| **Padding** | Extra pixels around the object centroid |
| **Downsample** | Resolution factor for crop extraction |
| **Label format** | Organize by subdirectory per class, or filename prefix |
| **Classification filter** | Select/deselect which classifications to export |
| **Format** | PNG, TIFF, JPEG |

For a brightfield (RGB) image, every format gives an ordinary 8-bit RGB picture. For a fluorescence or other non-RGB image, choose **TIFF**: each crop is then a `.tif` holding every channel at the image's bit depth (for example 5 channels at 16 bits), with the channel names and the pixel size (multiplied by the downsample). The file is an ImageJ TIFF and opens in QuPath and Fiji. PNG and JPEG cannot hold such crops; with either, that image is reported as failed before any crop is written and the message says to choose TIFF. In a project that mixes both kinds of image, TIFF works for all of them.

Output structure depends on the label format:

- **Subdirectory**: `crops/ClassName/image_obj001.png`
- **Filename prefix**: `crops/ClassName_image_obj001.png`

</details>

<details>
<summary><h3>Panel / Montage</h3></summary>

Compose **many project images into one multi-panel figure**. Instead of exporting each image to its own file, Panel / Montage renders a set of selected images with a single shared **export recipe**, then tiles them into one rows-by-columns montage with controllable spacing, an optional per-image caption, and a chosen background color. This is the export for a figure that compares conditions, timepoints, or samples side by side -- replacing the manual "export each image, then assemble in Illustrator or ImageJ" step.

> A **recipe** is the saved settings for how one image is exported. In panel mode you choose the recipe once, and QuIET applies it to every image in the figure so all panels are rendered the same way.

Panel / Montage has its own menu item -- **Extensions > QuIET > Panel / Montage Export...** -- which opens a dedicated wizard with a **3-step** flow:

1. **Step 1 -- Select images.** Choose which project images go into the figure. Image selection comes *before* the layout on purpose -- the grid size is suggested from how many images you pick.
2. **Step 2 -- Recipe.** Choose how a single image should be exported. The recipe can be any of QuIET's single-image categories (Rendered, Raw, Mask); the same recipe is applied to every image. You can accept the pre-filled settings and continue, or adjust them. Optionally **Save recipe...** to a `.json` file, or **Load recipe...** to reuse one.
3. **Step 3 -- Layout, captions and output.** Set the grid (rows x columns), the gutter spacing, the background color, the cell-fit mode and optional captions, then choose the output format and export. Click **Open layout preview...** for a separate, resizable, always-on-top window that shows the montage with thumbnails -- drag any image onto another to swap their positions and rearrange the figure.

![Panel / Montage Step 3 Layout, captions and output, set to a 2 x 4 grid with Same scale in every cell and a scale bar on every cell, beside the separate Panel Layout Preview window showing the eight thumbnails, each with its 200 µm scale bar](documentation/images/panel-montage-layout-preview.png)

The first time you open Panel / Montage Export, a short one-time introduction explains how recipes work; you can dismiss it permanently with "Do not show this message again."

<details>
<summary><strong>Getting started</strong> (read this first)</summary>

**What panel export does** -- Panel / Montage produces *one* combined montage figure from *many* project images, instead of one file per image. It reads images and metadata. It changes the project only when **Add to Workflow** is ticked on Step 1: it then records a "Panel / Montage Export" step in every source image's workflow history, which saves each image's data file (its objects are written back unchanged).

**Prerequisites** -- an open QuPath project with at least two images, and the images you want in the figure already present in that project.

**First run** -- open **Extensions > QuIET > Panel / Montage Export...** and follow the step order: pick images, then choose a recipe, then set the grid. The grid controls (rows and columns) only appear on Step 3, after images are selected -- this is deliberate, not a bug. QuIET seeds the grid to a near-square layout for your image count, which you can then adjust.

QuIET's panel/montage layout follows conventions established by figure-assembly tools for microscopy: Jan Brocher's [BioVoxxel Figure Tools](https://github.com/biovoxxel/BioVoxxel-Figure-Tools), [QuickFigures](https://github.com/grishkam/QuickFigures), and ImageJ's built-in *Make Montage* command -- a rows-by-columns grid with spacing between cells, uniform cell sizing, and optional per-image labels. QuIET deliberately differs in two ways: it exposes independent horizontal and vertical gutters in pixels (finer control than a single fractional border), and it builds each panel from a live QuIET export recipe rather than from pre-exported static images.

</details>

<details>
<summary><strong>Common tasks</strong></summary>

**Compose a figure from project images** -- open Panel / Montage, filter and check the images you want, pick or load a recipe, set rows x columns, set the X/Y gutter and background color, review the size estimate, choose an output format, and Export. The result is one montage file in `exports/panels/`.

**Save and reuse an export recipe** -- a recipe is the saved settings for how one image is exported, stored as a `.json` file. Configure the recipe on Step 2, then click **Save recipe...** to write the `.json`; later, click **Load recipe...** in panel mode to apply it again. You do **not** need a recipe file to make a panel -- without one, the recipe step pre-fills from your last-used settings. Save/Load is the reuse and reproducibility path.

**Add captions to each panel** -- turn on the filename caption, choose whether it sits **Above** or **Below** the image, optionally check metadata fields to print (each renders on its own line), and set the caption font size and color. Captions are drawn in the gutter band against the panel background color. These are a **Caption** -- distinct from the in-image **Info Label** and **Panel Label** features on the Rendered category.

**Filter a large project down to the right images** -- on Step 1, use the **Filter images** section: filter by name, by image type, and by metadata field/value to narrow the list, then check the specific images you want. The live "X selected" count confirms how many will be used. Panels fill the grid in the order images appear in this list (row-major: left to right, top to bottom).

</details>

<details>
<summary><strong>Advanced features</strong></summary>

**Output format and the 100-megapixel rule** -- The composed figure can be written as PNG, TIFF, JPEG, OME-TIFF, OME-TIFF Pyramid, or SVG. Figures **at or above 100 megapixels** are restricted to **OME-TIFF** output -- it streams to disk and does not need the whole figure in memory at once. When the figure crosses 100 MP the format combo rebuilds live and an amber notice explains why. SVG keeps a soft warning above 16 megapixels (a confirmation prompt at export, not a hard cap).

**Recipe categories** -- The Step 2 recipe can be Rendered, Raw, or Mask -- the single-image categories that produce exactly one image per source image. Object Crops is not offered (it produces many crops per image), Tiled is not offered (it produces many tiles per image), and Panel is not offered (no panels-of-panels). The recipe category's own format restrictions still apply: a recipe that forbids JPEG (a Mask, or real fluorescence Raw data) forbids JPEG for the panel output too.

**Annotation regions in a panel** -- When a Rendered recipe's **Export Region** is **One Image Per Annotation** (or a Raw recipe's is an annotation region), each cell shows the bounding box of that image's matching annotations, with the recipe's padding, drawn as a per-annotation export draws one region. An image with several matching annotations gets one cell around all of them. An image with none is skipped and named in the error list. **Global Matched** display settings are matched over the panel's images, each kind of image (pixel type and channel names) separately.

**Layout preview** -- The **Open layout preview...** button on Step 3 opens a separate, resizable, always-on-top window showing the composed grid with image thumbnails, the real gutters and background color, and caption placeholders drawn as horizontal bars. It updates live as you change the grid, gutters, background, cell-fit mode or captions. **Drag any image cell onto another to swap them** -- the arrangement in the preview is the order the figure is composed in. The window stays open beside the wizard so you can adjust settings and watch the result; its always-on-top is lifted automatically while an export runs so progress and result dialogs stay visible.

**Per-panel labels (A, B, C...)** -- Step 3 has a **Panel labels** section that prints a label inside each cell. Three styles are supported: **A, B, C** (uppercase, default for journal figures), **a, b, c** (lowercase, used by some journals), and **1, 2, 3** (numeric, intended for slides, posters, and other non-publication contexts). Pick the corner (upper / lower x left / right), font size (0 = auto-scale to cell size), bold, and label color; the renderer adds a luminance-based contrast outline automatically so the label stays legible on any background. Labels are drawn into the cell *image* area (not the caption band) and follow the same drag-reorder order the figure is composed in, so swapping cell positions also renumbers the labels.

**Image fit** -- The **Image fit** control on Step 3 decides how each image is fitted into its grid cell. All three modes **preserve the image aspect ratio** -- no mode distorts an image:

| Image fit | Behavior |
|---------------|-----------|
| **Fit (letterbox)** (default) | Scale the image to fit fully inside the cell; fill the leftover space with the background color. Nothing is cropped. |
| **Fill (crop)** | Scale the image to completely cover the cell; crop the overflow. Nothing is padded. |
| **Actual size** | Place the image at its native pixel size, centered in the cell; pad with background if smaller, crop if larger. |

**Cell size, same scale and scale bars** -- The **Cell size and scale bar** section on Step 3 controls how images of different sizes and pixel sizes line up:

- **Fixed cell size** makes every cell the given width x height in pixels. Off (the default), every cell takes the size of the largest rendered image.
- **Same scale in every cell** draws every image at one microns-per-pixel, so equal distances look equal across the figure. With **Fit**, the physically largest image fits its cell and smaller specimens sit inside theirs at the same scale; with **Fill**, the smallest image covers its cell and larger ones are cropped; with **Actual size**, images are resampled to the finest pixel size. It needs a pixel size on every image -- if one has none, images are fitted individually and the export lists which image lacked it.
- **Scale bar** draws the bar *after* each image is fitted, inside the visible part of the image (never in the letterbox margin, never cropped off by Fill). **Every cell** puts a bar in each panel; **Last cell only** draws one bar, which describes the whole figure only when *Same scale* is on (the wizard warns otherwise). With Same scale on, every bar has the same length. Set the corner, length in microns (0 = a round length near 15% of the cell width), color, font size and bold.

A scale bar set in a Rendered recipe is drawn on each image *before* fitting, so it is resized with the image and Fill can crop it. When a montage scale bar is chosen, the recipe's own bar is turned off automatically.

**An inset in every cell** -- The **Inset (zoom)** section on Step 3 adds one magnified inset to each cell of a figure made with a Rendered recipe (off by default). The inset is cut from the cell as rendered, so it shows the overlays and text the cell has, and is magnified by a whole number (2 to 16) with nearest-neighbor pixels. A frame in the **Frame color** goes on the source region and around the inset; no connecting lines are drawn.

| Source region | What each cell's inset shows |
|---------------|------------------------------|
| **Annotation of a class, in each image** (default) | The bounding box of an annotation of the chosen class in that image: draw a rectangle where the zoom should come from, in every image you want an inset on, and give it a class kept for this (for example *Inset*). With several, the top-most (then left-most) is used. Annotations of that class are not drawn as objects or listed in the legend, because the frame marks them. An image without one gets no inset. With a recipe that exports annotation regions, untick this class in the recipe's region class list so it does not widen the cell. |
| **Same part of every cell** | One region given as x, y, width and height, as fractions (0 to 1) of each cell image. |

The inset goes in the chosen **Corner**, unless that corner holds the montage scale bar, the panel letter, or the recipe's scale bar, info label, panel label, legend or color scale bar, or the inset would cover its own source region there; then the next free corner is used, in the order upper right, upper left, lower right, lower left. An inset is kept within half the cell: the magnification is lowered where it would be larger, and a source region too large even for 2x gets no inset. `panel_figure_info.txt` records the settings, the corners kept clear, and for each image the source region in image pixels, the magnification and the corner used, or why it has no inset. The settings are also listed in the panel's generated script. The Layout preview does not show insets, and with **Fill (crop)** an inset near a cropped edge can be cut off.

**Legends** -- With a Rendered recipe, **Legend** decides where its channel/stain legend, object class legend and color scale bar go:

- **Once, right of the panel** (default) and **Once, below the panel** draw one legend in a band beside the grid, at the caption font size, in the color that contrasts with the background. The cells are drawn without legends.
- One legend is drawn only when it is true for every cell. The channel legend must list the same channels in the same colors, and the color scale bar must have the same range (a Fixed or Shared map range). Object classes are pooled over the cells, unless one class is drawn in two colors.
- A part that differs between cells is drawn on each cell instead, and `panel_figure_info.txt` says which part and why. A mixed H&E and birefringence panel, for example, keeps each image's own channel legend.
- **Every cell** draws each cell's legends on the cell, as before v1.5.0. **None** draws none.

**Text background** in the same section applies the Outline, Box or Auto style to the panel letters and the montage's scale bars.

**Journal figure rules (Advanced mode)** -- the **Journal figure rules** section of Step 3 checks the figure against a journal's width, height, text size and resolution rules. Choose a journal (**None**, the default, turns the check off) and, where the journal gives several widths, a column type. Under it QuIET shows the journal's guidelines link and the date the values were read, and names any rule the journal's page does not state; those are not checked. Journals change their rules, so the link is the authority.

The layout is measured in pixels, so the check needs the **Figure resolution (dpi)** you will print or place the figure at (0 = not set; with 0 the advice only asks for it). QuIET converts the figure's width and height to millimeters and the smallest text of each kind that the figure draws (captions, the shared legend when the recipe draws a channel or object legend or a map's color scale, panel letters, scale bar labels) to points at that resolution, and compares them with the journal's values. Results appear as advice under **Cell size and scale bar**: what fails, by how much, and the size that would pass (for example, "at most 1051 px wide" or "a font of at least 21 px"). The dpi is used only for the check and the record; QuIET does not write it into the image file. **Custom** takes the widths (as maximums), maximum height, minimum text size and minimum resolution you type; an empty box is not checked, and the values are remembered. When a journal is chosen, `panel_figure_info.txt` records the journal, the rule values used, the link, the date accessed and the result of each check, computed on the figure as written.

| Journal | Guidelines page | Accessed | What QuIET checks |
|---|---|---|---|
| Nature | https://www.nature.com/nature/for-authors/final-submission | 2026-12-10 | width (89 mm single, 120-136 mm one and a half, 183 mm double column), height (page depth 247 mm), text at least 5 pt, photographic images at least 300 dpi |
| PLOS ONE, PLOS Biology | https://journals.plos.org/plosone/s/figures (the PLOS Biology page, https://journals.plos.org/plosbiology/s/figures, states the same values) | 2026-12-10 | width 66.8 to 190.5 mm, height at most 222.3 mm, text at least 8 pt, resolution at least 300 dpi |
| eLife | https://elife-rp.msubmit.net/html/elife-rp_author_instructions.html | 2026-12-10 | width at least 100 mm (200 mm for a full typeset page), resolution at least 300 dpi |

**Custom** checks the values you type in (column widths, maximum height, minimum text size, minimum resolution); leave a box empty for a rule you do not want checked. It has no guidelines link, so the record names the values as typed by you.

Science and Cell are not included: their guideline pages could not be read when these values were collected, and QuIET does not use values it has not read from the journal's own page. These are the mechanical rules only. A journal may also ask for a file format, color mode, fonts, or other things QuIET does not check, and a pass here is not a statement that a submission will be accepted. The check covers the text QuIET draws on the figure; text the recipe draws inside a cell (object names, "Draw as text only" annotation text, a legend drawn on every cell) is not measured, and the advice and the record say so when names or annotation text are on. A shared legend's width is included in the size only in the exported record, not in the live estimate.

The **Layout preview** window uses the same placement and scale-bar arithmetic as the export, so each cell shows where its image lands, at what scale, and with which bar. Point at a panel to read its image name, microns per figure pixel, visible image size and scale-bar length; enlarge the window to see each cell bigger.

**Reading the size estimate** -- Step 3 shows the composed pixel dimensions (from grid x cell size x gutters) and a rough output file-size estimate. The file-size figure is an estimate and varies with image content.

**The generated Groovy script** -- with **Add to Workflow** ticked, a Panel / Montage export records its settings as a Groovy configuration block in each source image's workflow history (`Automate > Show workflow command history`). It does not compose the figure: to make it again, re-run the export from the wizard, or save the recipe with **Save recipe...**. The wizard has no Copy Script or Save Script button in panel mode. The map overlay and color range a map recipe used are written to `panel_figure_info.txt`.

</details>

<details>
<summary><strong>Settings and preferences</strong></summary>

All panel settings persist across QuPath sessions, like every other QuIET setting. The keys live under the `quiet.panel.*` namespace in QuPath's standard preference system.

| Preference key | What it controls |
|----------------|------------------|
| `quiet.panel.rows` | Number of grid rows |
| `quiet.panel.cols` | Number of grid columns |
| `quiet.panel.gutterX` | Horizontal spacing between cells (and at the left/right edges), pixels |
| `quiet.panel.gutterY` | Vertical spacing between cells (and at the top/bottom edges), pixels |
| `quiet.panel.backgroundColor` | Panel background and gutter color |
| `quiet.panel.cellFitMode` | How images are fitted into cells (Fit / Fill / Actual size) |
| `quiet.panel.fixedCellSize` / `cellWidth` / `cellHeight` | Fixed cell size in pixels (off = largest image) |
| `quiet.panel.matchScale` | Draw every image at one microns-per-pixel |
| `quiet.panel.scaleBar.mode` | `NONE` / `EVERY_CELL` / `LAST_CELL` |
| `quiet.panel.scaleBar.position` / `lengthMicrons` / `color` / `fontSize` / `bold` | Montage scale bar corner, length (0 = auto), color, font size (0 = auto), bold |
| `quiet.panel.showFilenameCaption` | Whether the per-image filename caption is drawn |
| `quiet.panel.captionPosition` | Caption band above or below the image |
| `quiet.panel.metadataFields` | Which metadata fields to print, one line each |
| `quiet.panel.captionFontSize` | Caption font size |
| `quiet.panel.captionColor` | Caption text color |
| `quiet.panel.label.style` | Per-cell label style: `NONE` / `UPPER` (A,B,C) / `LOWER` (a,b,c) / `NUMERIC` (1,2,3) |
| `quiet.panel.label.position` | Corner the label is drawn in: `UPPER_LEFT` / `UPPER_RIGHT` / `LOWER_LEFT` / `LOWER_RIGHT` |
| `quiet.panel.label.fontSize` | Label font size in pixels (0 = auto-scale from cell size) |
| `quiet.panel.label.bold` | Whether the label is drawn in bold |
| `quiet.panel.label.color` | Label text color |
| `quiet.panel.inset.show` | Whether each cell gets an inset |
| `quiet.panel.inset.source` / `sourceClass` | `ANNOTATION` (an annotation of the class `sourceClass` in each image) or `FRACTIONS` |
| `quiet.panel.inset.sourceX` / `sourceY` / `sourceW` / `sourceH` | Source region as fractions of the cell image, for `FRACTIONS` |
| `quiet.panel.inset.magnification` / `position` | Whole-number magnification (2 to 16) and the corner tried first |
| `quiet.panel.inset.frameColor` / `frameWidth` | Frame color, and width in pixels (0 = auto) |
| `quiet.panel.journal` / `journalColumn` | Journal chosen for the figure check (empty = none), and its column type |
| `quiet.panel.figureDpi` | Figure resolution used by the journal check (0 = not set) |
| `quiet.panel.customJournal.*` | Values typed in for **Custom** |
| `quiet.panel.format` | Output format for the composed figure |
| `quiet.panel.recipeCategory` | Last-used single-image recipe category |

</details>

<details>
<summary><strong>Troubleshooting</strong></summary>

- **"This figure is 100 megapixels or larger"** -- the composed figure is at or above 100 MP, so standard PNG/TIFF/JPEG/SVG output is disabled. Fix: switch the output format to OME-TIFF, or reduce the grid size, the gutters, or the recipe resolution so the figure is under 100 MP.
- **"The figure is too large to compose in memory"** -- the whole figure is built as one in-memory image and a very large figure can exhaust QuPath's memory. Fix: reduce the figure size (fewer cells, higher recipe downsample), use OME-TIFF, or raise QuPath's memory limit (`-Xmx` launch option).
- **"This recipe file could not be read"** -- the selected `.json` is not a valid QuIET recipe, is from a newer QuIET version, or has been hand-edited into an invalid state. The panel recipe is left unchanged. Fix: re-create the recipe with **Save recipe...**; do not hand-edit recipe files.
- **JPEG is not available for the panel** -- the recipe is a Mask, or the images are real fluorescence / raw multi-channel data; lossy JPEG would corrupt the values, so QuIET excludes it (the same rule as the single-image categories). Fix: choose PNG, TIFF, or OME-TIFF.
- **Grid controls are missing** -- rows and columns appear only on Step 3, after at least one image is selected on Step 1. Fix: select images first, then advance.
- **Some images are missing from the panel** -- they may be filtered out (check the name/type/metadata filters on Step 1) or unchecked in the list; the panel uses only checked images. The "X selected" count confirms how many will be used.

</details>

| Option | Description |
|--------|-------------|
| **Select images** (Step 1) | The project images included in the figure. Filter by name, type, and metadata; check the images you want. |
| **Recipe** (Step 2) | A single-image export recipe (Rendered, Raw, or Mask) applied to every image. Load/Save as `.json`. |
| **Layout preview** (Step 3) | Separate always-on-top window: visual grid with thumbnails; drag images to swap/rearrange. |
| **Rows / Columns** | Grid dimensions; seeded near-square from the image count |
| **Gutter X / Gutter Y** | Horizontal and vertical spacing between cells, in pixels |
| **Background** | Background color of the figure and the gutters / caption bands |
| **Image fit** | Fit (letterbox), Fill (crop), or Actual size -- aspect ratio always preserved |
| **Cell size / Same scale** | Optional fixed cell size in pixels; optionally draw every image at one microns-per-pixel |
| **Scale bar** | Drawn after fitting: none, every cell, or last cell only; corner, length, color, font size, bold |
| **Legend** | A Rendered recipe's legends: once right of or below the grid (when true for every cell), on every cell, or none |
| **Text background** | Outline, Box or Auto for the panel letters and scale bars |
| **Inset (zoom)** | One magnified inset per cell of a Rendered recipe's figure (see *An inset in every cell*) |
| **Journal figure rules** | Advanced mode: check the figure against a journal's width, height, text size and resolution (see *Journal figure rules*) |
| **Captions** | Optional per-image filename caption plus metadata lines, drawn above or below each panel |
| **Panel labels** | Optional per-cell label inside the image area: A,B,C / a,b,c / 1,2,3, configurable corner, font size, bold, color |
| **Format** | PNG, TIFF, JPEG, OME-TIFF, OME-TIFF Pyramid, SVG -- restricted to OME-TIFF at or above 100 megapixels |

</details>

<details>
<summary><h3>Suggest Representative Images</h3></summary>

Picking "a typical image" for each condition by eye is easy to bias. **Suggest representative images...** ranks the images in each group by how close their measurements are to the group's average, so you can start from the most typical ones. It is a descriptive ranking to help choose example images, not a statistical test, and which images you show remains your choice.

**Where.** On the image-selection step (Step 1 of Panel / Montage, the last step of Image Export), beside **Select All** / **Deselect All**, in **Advanced** mode. It opens a separate window, *QuIET - Representative Images*, and leaves the wizard usable.

**What you choose.**
- **Group by metadata**: a project metadata key (for example `Treatment`); each value is a group. Images without a value for that key form a group named `(no value)`.
- **Values from**: Detections or Annotations.
- **Measurements**: one or more of that object type's measurements.

**What it reads.** The images shown in the wizard's list (so the name, type and metadata filters narrow it). For each image it reads the saved objects from the project, without opening pixels, and keeps only the sums. On a large project this takes a while; a progress bar and **Cancel** are shown, and a canceled read ranks nothing. Values come from each image's *saved* data: changes not yet saved in an image open in a viewer are not included, and the window names any image that is open.

**How it ranks.** An image's value for a measurement is the mean over its objects of the chosen type that have a value for it (`selection.csv` gives how many did). Within each group:
- with **one measurement**, the distance is the absolute difference between the image's mean and the group mean (the mean of the image means);
- with **several**, each measurement is first z-scored across all the images being ranked (sample standard deviation), and the distance is the Euclidean distance between the image and its group mean in those units, so a measurement with large numbers does not swamp the others.

Rank 1 is the closest image. Equal distances are ordered by image name. These cases are listed, never given a value:
- an image with no objects of the chosen type, or none with a value for a chosen measurement, or whose saved data could not be read: *excluded*, with the reason;
- a group with only one image that has values: *nothing to rank against*, and **Select** does not tick it;
- a measurement with the same value in every image cannot be z-scored: it is named and left out of the distance. If no chosen measurement varies, nothing is ranked.

The table shows group, image, number of objects, each measurement's image mean and group mean, the distance, the rank, whether the image is in the top N, and the status.

**Actions.** **Select the top N per group** (default 1), *replacing* or *adding to* the selection, ticks those images in the wizard's list; you can change the selection afterwards. **Save table...** writes the ranking as a CSV file.

**What the export records.** When you ticked images with **Select** in this wizard and then export, `selection.csv` is written beside the export's info file (`export_info.txt`, `mask_legend.txt` or `panel_figure_info.txt`). It has one row per image ranked: the grouping key and group, the image and its project ID, the object type, the number of objects, each measurement's image mean, number of objects with a value and group mean, the distance, the rank, the status, whether the image was `suggested`, whether it was `exported`, and the distance rule. Numbers use a decimal point; a value that does not exist is written `not available`.

For Rendered and Panel / Montage exports the suggested methods text (see *GeoJSON & Metadata Sidecars*) then gets one more sentence:
- when the exported images are exactly the suggested ones, it states the rule: *"The images were chosen as the image closest to its group mean in each group (groups by the image metadata "Treatment"; for each image, the mean of the detection measurement "Mean intensity" over its detections; distance: absolute difference between the image mean and the group mean of "Mean intensity"); the ranking is listed in selection.csv."*
- when you changed the selection after ticking: *"The images were chosen by the author, with a ranking of the images by closeness to their group mean (...) in selection.csv as a guide."*
- when you kept the suggestion but some images failed to export, it states the rule and how many of the suggested images were exported.

Without an applied suggestion, nothing is added and no `selection.csv` is written. The idea of ranking subjects by closeness to their group and keeping the evidence as `selection.csv` comes from Fiji's Figure Panel Builder (see *Acknowledgments*); no code was taken from it.

</details>

<details>
<summary><h3>GeoJSON & Metadata Sidecars</h3></summary>

**GeoJSON Export** -- An orthogonal option available alongside any export category. When enabled, QuIET exports all annotations and detections as a `.geojson` file per image -- useful for COCO/YOLO-style training pipelines that need geometry alongside image data. Enable via the **"Also export GeoJSON annotations"** checkbox on the image selection step.

**Metadata Sidecar Files** -- Every batch export automatically generates a human-readable `.txt` metadata file alongside the exported images. These files provide essential context for interpreting exports later, especially when shared with collaborators or loaded into external tools.

**Mask exports** produce `mask_legend.txt` containing:
- Label-to-class mapping (e.g., `1 = Tumor`, `2 = Stroma` for grayscale labels)
- Mask type, object source, boundary settings
- Pixel size after downsampling

**Rendered, raw, and tiled exports** produce `export_info.txt` containing:
- The QuIET and QuPath versions and the export time
- Channel names and colors (fluorescence) or stain vectors (brightfield H&E/H-DAB)
- Display settings: each channel's minimum and maximum for Current Viewer Settings, Saved Preset and Global Matched; for Per-Image Saved Settings a note that each image used its own (the ranges are in `export_manifest.csv`)
- Display scaling (rendered exports): linear, and any viewer gamma the export did not apply
- A suggested methods paragraph at the end (rendered exports; see below)
- The map overlay: source, channel, colormap, color range and opacity (map overlays only)
- Text and legends (rendered exports): text background and color, and each text element's settings
- Pixel size with downsample factor, for example `Pixel Size: 0.5 um/px (downsample 1x from 0.5 um/px)`
- Tile size and overlap (for tiled exports)

**Panel / Montage exports** produce `panel_figure_info.txt` beside the figure: the versions, the layout, the recipe, the map overlay (for a map recipe), the recipe's text and legend settings, where each legend went (once beside the grid, or on every cell and why), and the source images in placement order.

**Rendered and Panel / Montage exports** also write `export_manifest.csv` beside that file: one row per output file and displayed channel (for a panel, one group of rows per cell), to open in a spreadsheet. Each row gives:
- the output file (and panel cell), the source image name, and its file (URI or path) with the file's size in bytes and last-modified time
- the region exported (x, y, width, height in full-resolution pixels), the downsample, the source and output pixel size, and where the pixel size came from: `image file`, or `edited in QuPath` when it differs from what the file reported when QuPath opened it
- the display mode, the channel name and color, and the display minimum and maximum actually used for that image and channel -- filled in for **Per-Image Saved Settings** too
- the fraction of pixels below the minimum and above the maximum. These are measured on the exported region read at the export downsample, or coarser for large regions (at most about 4 million pixels); the `clipping_measured_at_downsample` column says at which downsample
- the scaling (`linear`, with a note when the viewer gamma was not 1) and the scale bar length drawn
- a brightfield RGB image has one row, with the channel color and clipping `not applicable`; a split-channel export has a row for the merged file and one for each channel file. A value QuIET could not read is written `not available`, never guessed.

**Record SHA-256 of each source file** (last step, **Advanced** mode, Rendered and Panel / Montage only, off by default) adds each source file's SHA-256 checksum to the manifest, so a reader can confirm a figure came from a given file. Whole-slide files can be gigabytes, so this can take minutes; the progress shows under the progress bar, and each file is read once. Only files on this computer are hashed; for others, and for formats split over several files, only the file QuPath opens is hashed, or `not available` is written. Size and modified time are always written.

**Suggested methods text.** `export_info.txt` (Rendered) and `panel_figure_info.txt` (Panel / Montage) end with a paragraph ready to paste into a methods section. Every sentence is built from a value QuIET set or read during this export: the QuPath and QuIET versions; the pixel size and downsample; the display mode and ranges (stated once when one range applied to every image, otherwise a pointer to `export_manifest.csv`); linear scaling and any gamma the export did not apply; channel colors or stain vectors; the classifier, map or object classes drawn; the scale bar length; the region rule; split channels; the output format and whether it is lossy; and, for a panel, that one recipe was applied to every cell and whether the cells share a scale. A sentence whose fact is unknown is left out. The text does not describe acquisition, sample preparation, analysis or later editing; add those yourself. From the export of two images:

```
Images were exported from QuPath 0.7.0 with QuIET 1.5.1 at 1 um/px (2x downsample of 0.5 um/px). Each file shows the whole image. Each image was displayed with its own saved display range, with linear scaling; the range used for each image and channel is listed in export_manifest.csv. Channels were shown in these colors: Channel 1 #FFFFFF. Scale bars represent 20 um. Files were written as PNG (lossless).
```

Images with different channel configurations are automatically grouped in the metadata file. Metadata writing never interrupts the export -- failures are logged but silently ignored.

</details>

---

<details>
<summary><h2>Script Generation</h2></summary>

Every single-image export (Rendered, Mask, Raw, Tiled, Object Crops) produces a **self-contained Groovy script** that:

- Runs standalone in QuPath's script editor (no extension dependencies)
- Names the QuIET and QuPath versions that wrote it in its header
- Contains all configuration as editable variables at the top
- Rendered, Mask, Raw and Tiled scripts process the images you selected, in a batch loop. The list is the `exportImageNames` block at the end of the script, and images are matched by name. Empty the list to process every image in the project; a selection of the whole project writes no list. The Object Crops script works on the open image, so use the script editor's **Run for project** to run it on several
- Reports progress and error counts
- Draws scale bars, labels, legends, color scale bars and annotations drawn as text with a copy of QuIET's own drawing code (the `quiet...` functions in the script), so its images match QuIET's pixel for pixel
- Can be saved, version-controlled, and shared

What a script does not reproduce:

- **SVG**: a script for an SVG export writes PNG, because SVG output needs QuIET.
- **Per-Image Saved Settings**: the script reads each image's saved brightness and contrast when it runs, so a change you save later changes its output.
- **Panel / Montage**: its script only records the settings (see the Panel / Montage section).
- **`export_manifest.csv`, `selection.csv` and the suggested methods text**: a script writes none of them; only an export run from the wizard does.
- A classifier chosen as **(Active Overlay)** is the viewer's live classifier, not one saved in the project, so a script cannot load it; such an export is not added to the workflow history.

Use the **Copy Script** or **Save Script...** buttons on the last step (shown in **Advanced** mode) to capture the generated script before or after running an export. When **Add to Workflow** is ticked (the default), the script is also added to each exported image's workflow history.

</details>

<details>
<summary><h2>Output Structure</h2></summary>

Exports are written to a configurable output directory. The default structure under a QuPath project is:

```
<project>/
  exports/
    rendered/                # Rendered image exports
      image_001.png
      export_info.txt        # Channel info, display settings, pixel size, methods text
      export_manifest.csv    # Per file and channel: source, region, range used, clipping
      selection.csv          # Only after "Suggest representative images": the ranking
    masks/                   # Label/mask exports
      image_001.png
      mask_legend.txt        # Label-to-class mapping, pixel size
      selection.csv          # Only after "Suggest representative images"
    raw/                     # Raw pixel data exports
      image_001.tif
      export_info.txt        # Channel info, pixel size
    tiles/                   # Tiled ML exports
      <image_name>/
        <image_name> [x=0,y=0,w=512,h=512].tif
        <image_name> [x=0,y=0,w=512,h=512].png   (label tile)
      export_info.txt        # Channel info, tile params, pixel size
    crops/                   # Object crop exports
      <ClassName>/
        <image_name>_obj001.png
    panels/                  # Panel / Montage composed figures
      panel_figure.png
      panel_figure_info.txt  # Layout, recipe, sources, methods text
      export_manifest.csv    # Per cell: source, region, range used, clipping
      selection.csv          # Only after "Suggest representative images": the ranking
```

Tile names come from QuPath's `TileExporter`: when the downsample is not 1, `d=<downsample>,` comes first inside the brackets, and a label tile that would have the image tile's extension gets `-labelled` added. Other filenames are sanitized using QuPath's `GeneralTools.stripInvalidFilenameChars()` for cross-platform compatibility.

</details>

<details>
<summary><h2>Output filenames</h2></summary>

Each export is named after its project image, with an optional **Filename Prefix** and **Filename Suffix** set on the image-selection step. A live preview shows the result for the first selected image.

**Drop source file extension** (on by default) removes the original file's extension first, so `slide.tif` exports as `slide.png` rather than `slide.tif.png`:

| Image name in project | Output base name |
|---|---|
| `slide.tif`, `slide.SVS` | `slide` |
| `slide.ome.tif`, `slide.ome.zarr` | `slide` (the compound extension goes as a unit) |
| `scan.vsi - 20x_01`, `exp.czi - Scene #1` | `scan - 20x_01`, `exp - Scene #1` |
| `Dose 1.5 mg`, `sample.v2` | unchanged -- only known image extensions are removed, never "whatever follows the last dot" |

If another image **in the project** would end up with the same name (`a.tif` and `a.czi`), both keep their extension so neither export overwrites the other. The check covers the whole project rather than just the current selection, so an image's output name does not change depending on what else you happened to select.

**Generated scripts name files identically.** A script copied or saved from the wizard carries the same prefix, suffix, extension rule and project-wide collision check, and sanitizes names exactly as the wizard does (invalid filename characters are removed; spaces are kept). Scripts generated before v1.2.12 replaced spaces and other characters with `_` and ignored the prefix and suffix, so their filenames could differ from the wizard's.

What the naming options do **not** touch:

- The `{imageName}` info-label placeholder and Panel / Montage captions always show the full project image name, extension included -- a project can hold several versions of one image, and the label should say which one you are looking at.
- Tile files inside a Tiled export folder are named by QuPath's own `TileExporter` (`name [x=...,y=...]`). The per-image folder follows the options above; the tiles inside it do not take the prefix or suffix.

</details>

<details>
<summary><h2>Preferences</h2></summary>

The wizard window does not block QuPath: while it is open you can still switch images, check an image's pixel dimensions and calibration in the **Image** tab, or adjust brightness/contrast before choosing a downsample. Only one wizard is open at a time -- choosing the menu item again brings the existing window forward -- and the wizard closes itself if you open a different project, since its image list would no longer apply.

All wizard settings are automatically persisted across QuPath sessions. When you reopen the export wizard, your previous configuration (mask type, downsample, format, padding, etc.) is restored.

Preferences are stored in QuPath's standard preference system under the `quiet.*` namespace.

</details>

<details>
<summary><h2>Building from Source</h2></summary>

```bash
# Clone the repository
git clone https://github.com/uw-loci/qupath-extension-image-export-toolkit.git
cd qupath-extension-image-export-toolkit

# Build the extension JAR (includes all dependencies)
./gradlew shadowJar

# The JAR is at: build/libs/qupath-extension-image-export-toolkit-*-all.jar
```

### Other Gradle Tasks

```bash
# Run all tests
./gradlew test

# Compile only (quick check)
./gradlew compileJava

# Clean build artifacts
./gradlew clean
```

### Project Structure

```
src/main/java/qupath/ext/quiet/
  QuietExtension.java              # Extension entry point
  advice/
    AdviceItem.java                # Single advice result (severity, title, config section ref)
    AdviceSeverity.java            # ERROR, WARNING, INFO
    ImageContext.java              # Per-image metadata for advice checks
    DuplicateImageChecker.java     # Repeated and near-duplicate image check
    PublicationAdviceChecker.java  # QUAREP-LiMi guideline checks
  export/                          # Export logic + script generation
    ExportCategory.java            # RENDERED, MASK, RAW, TILED, OBJECT_CROPS, PANEL
    OutputFormat.java              # PNG, TIFF, JPEG, OME_TIFF, OME_TIFF_PYRAMID, SVG
    RenderedExportConfig.java      # Rendered export configuration with sub-config records
    RenderedImageExporter.java     # Rendered export logic
    MaskExportConfig.java          # Mask/label export configuration (rejects JPEG)
    MaskImageExporter.java         # LabeledImageServer-based mask export
    RawExportConfig.java           # Raw pixel export configuration
    RawImageExporter.java          # Raw pixel export logic
    TiledExportConfig.java         # Tiled ML export configuration
    TiledImageExporter.java        # TileExporter-based tiled export
    ObjectCropConfig.java          # Object crop export configuration
    ObjectCropExporter.java        # Per-object crop export logic
    PanelExportConfig.java         # Panel / Montage export configuration
    CellFitMode.java               # FIT_LETTERBOX, FILL_CROP, ACTUAL_SIZE (aspect preserved)
    ExportRecipe.java              # Gson-serialized .json single-image recipe (load/save)
    PanelComposer.java             # Grid composition: background, gutters, cell-fit, captions
    CaptionRenderer.java           # Multi-line gutter caption renderer (panel mode)
    PanelImageExporter.java        # Renders each image via the recipe, composes once, writes once
    GeoJsonExporter.java           # GeoJSON annotation export
    BatchExportTask.java           # JavaFX Task for background batch processing
    ExportResult.java              # Export outcome tracking
    ClassNames.java                # Class-name matching for annotation filters
    ImageNames.java                # Output base names (extension rule, collision check)
    PanelCellGeometry.java         # Common microns-per-pixel and placement for panel cells
    ScaleBarRenderer.java          # Java2D scale bar with background box support
    ColorScaleBarRenderer.java     # Color-mapped legend for map overlays
    MapOverlaySource.java          # Where a map overlay comes from: project density map or map file
    MapFilePattern.java            # Finds each image's map file from a token pattern
    MapLayer.java                  # One map channel over an image: placement, nearest/bilinear drawing, color range
    MapPlacement.java              # Where a map's grid sits on its image (the Placement: line)
    MapThreshold.java              # A map's Threshold: line, and whether two maps were cut alike
    MapRangeScanner.java           # One shared map range from percentiles over many images
    TiffDescription.java           # Reads a TIFF's ImageDescription (classic and BigTIFF), channel units and angle periods
    PanelLabelRenderer.java        # Panel letter label renderer (A, B, C...)
    InfoLabelRenderer.java         # Per-image metadata text stamp renderer
    InsetRenderer.java             # Magnified-inset / detail-panel renderer (Java2D utility)
    PanelInset.java                # Panel / Montage inset settings (source, magnification, corner, frame)
    PanelInsetRenderer.java        # Per-cell inset: source region, corner kept clear, record lines
    AnnotationTextRenderer.java    # Annotations of one class drawn as their name only
    TextRenderUtils.java           # Shared text rendering (outlined text, font sizing)
    ExportMetadataWriter.java      # Metadata sidecar file writer
    ExportManifest.java            # export_manifest.csv rows, clipping fractions, source SHA-256
    ExportRecorder.java            # Builds manifest rows from an open image as the renderers draw it
    AnnotationRegions.java         # The regions and file names of a per-annotation export
    MethodsText.java               # The "Suggested methods text" paragraph
    RepresentativeRanking.java     # Ranks images by closeness to their group mean; selection.csv
    ImageMeasurementSummary.java   # Per-image measurement sums read from the saved hierarchy
    GlobalDisplayRangeScanner.java # Global min/max display range computation
    ScriptGenerator.java           # Script generation dispatcher
    RenderedScriptGenerator.java   # Groovy script for rendered export
    MaskScriptGenerator.java       # Groovy script for mask export
    RawScriptGenerator.java        # Groovy script for raw export
    TiledScriptGenerator.java      # Groovy script for tiled export
    ObjectCropScriptGenerator.java # Groovy script for object crop export
    PanelScriptGenerator.java      # Groovy script for panel / montage export
  ui/
    ExportWizard.java              # Main wizard window (Simple/Advanced mode toggle)
    CategorySelectionPane.java     # Step 1: category cards (five cards)
    SectionBuilder.java            # Collapsible TitledPane section factory
    RenderedConfigPane.java        # Step 2a: rendered options (smart defaults, live preview)
    MaskConfigPane.java            # Step 2b: mask options (no JPEG)
    RawConfigPane.java             # Step 2c: raw options
    TiledConfigPane.java           # Step 2d: tiled options
    ObjectCropConfigPane.java      # Step 2e: object crop options
    PanelRecipePane.java           # Panel Step 2: recipe category + embedded config + load/save
    PanelLayoutPane.java           # Panel layout step: grid, gutters, background, cell-fit, captions, output
    ImageSelectionPane.java        # Step 3: image list + run + advice button (Step 1 in panel mode)
    RepresentativeImagesWindow.java # "Suggest representative images" window
    PanelLayoutPreview.java        # Panel layout preview window (drag to swap cells)
    ThemeColors.java               # Text colors that suit QuPath's light and dark themes
    ImageEntryItem.java            # Wrapper for ProjectImageEntry in the image selection list
    GuidelinesPane.java            # QUAREP-LiMi context-sensitive guidelines (Step 2 right panel)
    PublicationAdvicePane.java     # Floating advice dialog with section references
  preferences/
    QuietPreferences.java          # Persistent preference storage

src/main/resources/
  qupath/ext/quiet/ui/
    strings.properties             # All UI strings (i18n-ready)
    images/category_*.png          # Category card icons
  qupath/ext/quiet/export/
    map-overlay-helpers.groovy     # Map file lookup, map reading and shared range for generated scripts
  META-INF/services/
    qupath.lib.gui.extensions.QuPathExtension
```

</details>

<details>
<summary><h2>Known Limitations</h2></summary>

- **OME-TIFF Pyramid** requires `qupath-extension-bioformats` to be installed alongside QuIET. Without it, pyramid exports fall back to flat OME-TIFF.
- **SVG export** uses the JFreeSVG library for vector rendering. The base image is embedded as a raster element; annotations are always rendered as vector paths. Detections are rendered as vector paths up to the per-export **SVG vector detection cap** (default 1000); above the cap, detections are rasterized into the embedded base image so the document stays browser-viewable. Set the cap to `0` to keep every detection as a vector path regardless of count and accept the file size. Single-image SVG is available only for Rendered exports; a Panel / Montage can also be written as SVG.
- **Raw channel selection** lists the channels of the open image (or the first project image) and leaves channels out by position, so the selected images should share a channel order.
- **Tiled GeoJSON** produces one GeoJSON file per tile via QuPath's `TileExporter.exportJson()` API (not a single consolidated file).
- Rendered export with classifier overlay requires a pixel classifier saved in the QuPath project.
- A project density map overlay requires a density map saved in the QuPath project (**Analyze > Density maps > Create density map...**). A map file overlay needs one map file per image, either covering the whole image or placed by a `Placement:` line. Of categorical channels, only a *class index* with `P(<class>)` channels is drawn in class colors.
- **Display Settings** "Current Viewer" mode requires an image to be open in the viewer at export time. "Saved Preset" mode requires presets saved via QuPath's Brightness & Contrast dialog.
- **Panel / Montage** composes the whole figure as one in-memory image. Figures at or above 100 megapixels are restricted to OME-TIFF output; very large panels may still need a higher QuPath memory limit (`-Xmx`). See Troubleshooting in the Panel / Montage section.
- **Panel / Montage** fills cells in the order images appear in the Step 1 selection list (row-major, left to right, top to bottom). Open the Layout preview window to drag any cell onto another and swap their positions; the arrangement you leave the preview in is what the figure is composed in.
- A panel **export recipe** is a saved `.json` file. A recipe file that has been hand-edited into an invalid state is rejected with an error rather than silently corrected.

</details>

<details>
<summary><h2>Roadmap</h2></summary>

Future releases may include:

- Contour/outline mask export
- COCO/YOLO annotation format export

A Panel / Montage can draw one inset per cell (**Inset (zoom)** section, Layout step). Connecting lines between the source region and the inset, and more than one inset per cell, are not built; use a vector editor such as [Inkscape](https://inkscape.org/), Affinity Designer or Adobe Illustrator for those. Single-image insets are not available from the wizard.

See `documentation/POTENTIAL_FEATURES.md` for detailed implementation plans.

</details>

---

## Support

For general support and feature requests, please post on the [image.sc forum](https://forum.image.sc/) with the `#qupath` tag and mention `@Mike_Nelson` to flag the topic for my attention.

## How to cite

If you use QuIET in published work, please cite the repository and the version you used (`uw-loci/qupath-extension-image-export-toolkit`, for example v1.3.1; `export_info.txt` records it), and QuPath:

> Bankhead P, et al. QuPath: Open source software for digital pathology image analysis. *Scientific Reports* 7, 16878 (2017). https://doi.org/10.1038/s41598-017-17204-5

If you followed the publication checklists that QuIET's advice is built on, cite them too:

> Schmied C, Nelson MS, et al. Community-developed checklists for publishing images and image analyses. *Nature Methods* 21, 170-181 (2024; published online 2023). https://doi.org/10.1038/s41592-023-01987-9

If you used the **Simulate color vision** preview, the method is:

> Machado GM, Oliveira MM, Fernandes LAF. A physiologically-based model for simulation of color vision deficiency. *IEEE Transactions on Visualization and Computer Graphics* 15(6), 1291-1298 (2009). https://doi.org/10.1109/TVCG.2009.113

## License

This project is licensed under the Apache License 2.0 - see the [LICENSE](LICENSE) file for details.

## Acknowledgments

Built on top of [QuPath](https://qupath.github.io/), an open-source platform for bioimage analysis. QuIET leverages QuPath's `LabeledImageServer`, `TileExporter`, `TransformedServerBuilder`, and `ImageWriterTools` APIs.

The export record, the suggested methods text, the representative-image suggestion and several of the advice checks were prompted by two other figure-making tools. They are credited as inspiration only; no code was taken from either:

- Figure Panel Builder, an ImageJ/Fiji plugin by Jamie Malcolm (BSD-3-Clause): https://github.com/Jay2owe/FigurePanelBuilder, https://imagej.net/plugins/figure-panel-builder
- PyFigures by Benoit Aigouy (BSD-2-Clause): https://github.com/baigouy/PyFigures

## AI-Assisted Development

This project was developed with assistance from [Claude](https://claude.ai) (Anthropic). Claude was used as a development tool for code generation, architecture design, debugging, and documentation throughout the project.
