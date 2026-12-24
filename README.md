# MDir_FX — Smart Media Organizer

MDir_FX is a media organization tool designed to help manage photos and videos on external storage devices. It provides features such as duplicate detection, batch copying, and date/time editing.

> **Warning**  
> This project is currently under development and is not yet ready for public use. Use it at your own risk. The author is not responsible for any data loss, file corruption, or other damage caused by using this software.

## Overview

MDir_FX helps organize pictures and videos, especially when transferring or maintaining media collections on external hard drives.

The project is developed using:

- OpenJDK 25
- OpenJFX 27.0.1.1

## Features

- Date and time editor
- Duplicate detection to help save storage space
- Batch copy functionality
- Support for common image, video, and RAW file formats

## License

This project is licensed under **GNU GPL v3 or later**. See the full text in `LICENSE`.

Third-party dependency licenses are tracked in `THIRD_PARTY_LICENSES.md`.

## Third-Party Repositories

| Library                | License                       | Project URL                                      | Notes                                    |
|------------------------|-------------------------------|--------------------------------------------------|------------------------------------------|
| Apache Commons Imaging | Apache-2.0                    | https://github.com/apache/commons-imaging        |                                          |
| BootstrapFX            | MIT                           | https://github.com/kordamp/bootstrapfx           |                                          |
| Ikonli                 | Apache-2.0                    | https://github.com/kordamp/ikonli                | Multiple icon packs are used             |
| JavaCV / JavaCPP       | Apache-2.0 OR GPLv2+CE        | https://github.com/bytedeco/javacv               | Includes native preset artifacts         |
| Metadata Extractor     | Apache-2.0                    | https://github.com/drewnoakes/metadata-extractor |                                          |
| OpenJFX                | GPLv2 with Classpath Exception| https://github.com/openjdk/jfx                   | GPLv2+CE                                |
| OSHI                   | MIT                           | https://github.com/oshi/oshi                     |                                          |
| SQLite JDBC            | Apache-2.0                    | https://github.com/xerial/sqlite-jdbc            |                                          |
| Thumbnailator          | MIT                           | https://github.com/coobird/thumbnailator         |                                          |
| TwelveMonkeys ImageIO  | BSD 3-Clause                  | https://github.com/haraldk/TwelveMonkeys         | Modules: imageio-jpeg, imageio-tiff      |
| VLCJ / VLCJ-JavaFX     | GPLv3                         | https://github.com/caprica/vlcj                  | vlcj-javafx pulls compatible vlcj native |

## Supported File Formats

| Category    | Formats                                                   |
|-------------|-----------------------------------------------------------|
| Video       | 3GP, AVI, MKV, MOV, MP4, MPG                              |
| Image       | BMP, GIF, HEIC, JPG, PNG, TIFF                            |
| RAW         | CR2, DNG, NEF(not tested)                                 |
| Plus others | with ffmpeg we can convert other formats for viewing them |

The image viewer decodes HEIC with the FFmpeg executable supplied by JavaCV's
native preset; a separate FFmpeg installation is not required. RAW previews
use a decodable embedded colour image, so files without one cannot be previewed.
The viewer tries an embedded JPEG first and stores loaded RAW previews in the
folder's thumbnail database. Cached previews are refreshed when the source changes.
For CR2 files, it first attempts to load the full-size embedded JPEG before
falling back to the smaller thumbnail.
## Development Status

MDir_FX is still under active development and should be considered experimental.

Use this software carefully, especially when working with important media files. It is strongly recommended to keep backups before copying, editing, or organizing files with this application.

## Compiling the Project

### Control styling

`src/main/resources/themes/shared/shared.css` defines the common JavaFX
`.button` appearance and states. Dark button colors are defined in
`themes/dark/palette.css`; light button colors are in `themes/light/controls.css`.
Screen stylesheets import their theme's `controls.css`; new windows should load
it as well. Controls without application-specific rules use the JavaFX defaults.

Add the `primary` or `destructive` style class for a reusable variant. For a
screen-specific appearance, add another class and override only the needed
properties, for example `.button.my-action` and `.button.my-action:hover`.
More specific selectors and inline styles take precedence over the shared
defaults; avoid repeating a global `.button` rule in screen stylesheets.

The dark palette also defines the main workspace and table colors, alongside
the colors already used by the date editor. Other dark styles and some inline
Java styles still contain their own colors.

### Required Versions

- JDK 25 or later (Maven and the application runtime)
- JavaFX 27.0.1.1

### Merge move tests

Run the merge regression tests without opening JavaFX:

```powershell
mvn -q '-Dtest=MergeMoveWorkflowTest,MergeMoveServiceTest,MergeDialogControllerTest' test
```

The move tests use JUnit temporary directories, not your media folders. Add new
filesystem scenarios to `MergeMoveWorkflowTest` or `MergeMoveServiceTest`.

For an IntelliJ modular application run, add the following VM options to the
run configuration to allow JavaFX, SQLite, and JNA to load native libraries:

```text
--enable-native-access=javafx.graphics,org.xerial.sqlitejdbc,com.sun.jna
--enable-native-access=ALL-UNNAMED
```

### IntelliJ IDEA Module Configuration

The IntelliJ IDEA `.iml` module file should look similar to the following:
```xml
<?xml version="1.0" encoding="UTF-8"?>
<module version="4">
  <component name="AdditionalModuleElements">
    <content url="file://$MODULE_DIR$" dumb="true">
      <sourceFolder url="file://$MODULE_DIR$/src/main/resources/bundle" type="java-resource" />
      <sourceFolder url="file://$MODULE_DIR$/src/main/resources/fonts" type="java-resource" />
      <sourceFolder url="file://$MODULE_DIR$/src/main/resources/img" type="java-resource" />
      <sourceFolder url="file://$MODULE_DIR$/src/main/resources/sql" type="java-resource" />
      <sourceFolder url="file://$MODULE_DIR$/src/main/resources/themes" type="java-resource" />
    </content>
  </component>
</module>
```

### Release build scripts

If you want to recreate the distributable release folder on another computer, use:

- `scripts/build-release.ps1` on Windows
- `scripts/build-release.sh` on macOS/Linux

These scripts build the project, copy runtime dependencies, create the `release/` folder, and optionally zip it.

### Debug run scripts

For module-path debugging without Maven's exec plugin, use:

- Windows PowerShell: `powershell -ExecutionPolicy Bypass -File .\scripts\run-debug.ps1 -SkipTests`
- Windows batch: `scripts\run-debug.bat -SkipTests`
- macOS/Linux: `chmod +x scripts/run-debug.sh && ./scripts/run-debug.sh -SkipTests`

The debug scripts build with the `debug-modulepath` profile and then launch `com.girbola/com.girbola.Launcher` directly with `java --module-path`.

## JavaFX Scene Builder 24.0.1
Libraries need to be installed manually:
```
ikonli-bootstrapicons-pack-12.3.1.jar
org.kordamp.ikonli:ikonli-bootstrapicons-pack:12.4.0
org.kordamp.ikonli:ikonli-core:12.4.0
org.kordamp.ikonli:ikonli-ionicons4-pack:12.4.0
org.kordamp.ikonli:ikonli-javafx:12.4.0
org.kordamp.ikonli:ikonli-material2-pack:12.4.0
org.kordamp.ikonli:ikonli-materialdesign2-pack:12.4.0

```
