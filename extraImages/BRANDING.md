# App branding assets

The app icon source is the upstream Unciv store icon at
`android/uncivicon-playstore.png`, an opaque 512 × 512 square. The logo is by
yairm210 and u-ndefine, licensed under CC BY 4.0, with component credits in
[Credits](../docs/Credits.md). The source is retained byte-for-byte from
[Unciv 5.0.6](https://github.com/yairm210/Unciv/blob/40335c99896927593a87f0556fadd7628a3c417e/android/uncivicon-playstore.png).

Regenerate the platform icon sizes from the public repository on macOS:

```sh
swift extraImages/generate-brand-assets.swift --icons-only
swift ios/app-store-assets/generate-launch-artwork.swift
```

The first command exports the opaque iOS 1024 × 1024 AppIcon, Android web/store
copies, shared/desktop icons, ICO files, and documentation icons. Run it without
`--icons-only` to also regenerate the banner and social artwork from the source.
Legacy filenames remain for compatibility.

The second command exports the square 3x startup marks from the same source.
UIKit's launch storyboard, the shared iOS initialization screen and the home
header read `LaunchMarkTransparent@3x.png`. Its alpha is limited to the UI mark's
rounded corners. The existing
startup background and layout are retained.

Android launcher PNGs in `android/res/mipmap-*` and their background colors use
the original upstream resources. Their legacy, round and adaptive variants are
maintained together when syncing upstream. The generator preserves these native
resources. System launcher masks are applied at runtime. See
[Android's adaptive icon guidance](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive).

Game maps, unit/terrain illustrations, functional UI glyphs, monochrome
notification status symbols, tutorial screenshots and historical release/design
archives are separate content, not app-brand artwork. Regeneration does not
overwrite them. These commands generate resources only; they do not build,
install, run tests, publish, or upload any application.
