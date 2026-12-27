<img src="src/main/resources/assets/modern_screenshot_gallery/icon.png" alt="Modern Screenshot Gallery" width="88" align="left">

# Modern Screenshot Gallery

Ever taken a dozen screenshots of the same build just to get the lighting right? Modern Screenshot Gallery lets you flip through them, pick a favorite, and touch it up without leaving Minecraft.

Open the gallery from the title screen or the pause menu. The **Open screenshot gallery** shortcut is unbound by default. You can assign a key under **Options → Controls → Key Binds**.

Hold <kbd>Ctrl</kbd> and scroll to resize the thumbnails. You can use the date filter to find a recent shot, and click the star to add it to your favorites.

![The gallery showing four columns of screenshots with filenames and capture dates](img/gallery.webp)

Click a screenshot to take a closer look. Scroll to zoom, drag to pan, and double-click to reset the view. Use the arrows on either side of the picture or the <kbd>←</kbd> and <kbd>→</kbd> keys to browse the rest.

![A forest screenshot open in the full-size viewer](img/preview.png)

In the pause menu, look for the little landscape button next to **Back to Game**.

![The gallery button beside Back to Game in the pause menu](img/pause.png)

## Editing screenshots

Just took a screenshot with <kbd>F2</kbd>? Open chat and click **Preview**, **Copy**, or **Edit**. You can also right-click an older screenshot in the gallery to edit it.

### Annotate

Mod supports annotation on image, you can draw an arrow to the entrance of your base, circle a detail, or add a note. You can use **Mosaic** to pixelate part of the picture before copying it to your clipboard.

![A red arrow and a text label pointing out giant mushrooms in the Annotate tab](img/annotate.webp)

### Adjust

Try a preset or fine-tune the exposure, contrast, saturation, and color temperature yourself. You can also crop, rotate, and flip the picture. Hold the comparison button to see the original.

![The Cinematic preset and color adjustments applied to a coastal forest screenshot](img/adjust.webp)

### Watermark

Choose a style such as **Signature bar**, **Frosted glass**, or **Instant print**. Click any text in the preview to switch between your player name, world or server name, screenshot time, and custom text. You can hide individual fields or choose **Set default** to reuse your settings.

![The same Nether screenshot in three watermark frames with a player name, avatar, and timestamp](img/watermark.webp)

When you’re happy with the result, click **Save a copy**. Editing `sunset.png` creates `sunset_edited.png` alongside the original.

## Installation

Modern Screenshot Gallery is a client-side mod for Minecraft Java Edition. Place the JAR for your Minecraft version and loader in your instance’s `mods` folder along with the dependencies listed below.

- **Fabric** requires [Fabric API](https://modrinth.com/mod/fabric-api) and [Forge Config API Port](https://modrinth.com/mod/forge-config-api-port).
- **NeoForge** requires [Forge Config API Port](https://modrinth.com/mod/forge-config-api-port).
- **Forge** requires no additional dependencies.

On Linux, copying images requires `wl-copy` from the `wl-clipboard` package on Wayland, or `xclip` on X11.

## FAQ

<details>
<summary>Where does the gallery look for screenshots?</summary>

The gallery reads PNG, JPG, JPEG, and BMP files directly inside your instance’s `screenshots` folder. It skips subfolders and keeps thumbnails in memory only.

To clean up a series of shots, click **Select** and drag across the thumbnails. Move to the top or bottom edge to scroll. **Deletion is permanent**, so check the filenames before confirming.

</details>

<details>
<summary>Does the mod save my coordinates in screenshots?</summary>
**No extra metadata is written by default.** Under **Options → Privacy**, you can opt in to embedding graphics settings, dimension and biome, world or server name, and coordinates. Anyone who receives the original PNG can read any details you enable.

Watermarks are visible in the image itself. They appear in the copies you save or paste even when metadata is disabled.

</details>

## Development with Stonecutter

This project uses [Stonecutter 0.10.1](https://plugins.gradle.org/plugin/dev.kikugie.stonecutter/0.10.1) to build multiple Minecraft and loader combinations from one source tree. [settings.gradle.kts](settings.gradle.kts) lists the targets, [stonecutter.gradle.kts](stonecutter.gradle.kts) defines the loader flags, and each target has its own `gradle.properties` under [versions/](versions/).

To build all targets, install JDKs 17, 21, and 25. Run the Gradle Wrapper from the project root.

```powershell
# Build and test every target
.\gradlew.bat buildAll

# Launch a single development client or build just its JAR
.\gradlew.bat :1.21.1-neoforge:runClient
.\gradlew.bat :1.21.1-neoforge:buildAndCollect
```

To work on a different target in your editor, switch the active project with Stonecutter. This updates the conditional code in [src/](src/). Before committing, reset it to the repository default, `26.4.1-fabric`.

```powershell
.\gradlew.bat "Set active project to 1.21.1-neoforge"
.\gradlew.bat "Reset active project"
```

## License

Licensed under the [GNU General Public License v3.0 only (GPL-3.0-only)](LICENSE).
