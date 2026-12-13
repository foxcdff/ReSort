# ReSort SVG icons

Put your SVG icons in this folder. Android loads them from `app/src/main/assets/icons/` through Coil's SVG decoder.

## Filenames currently used by MainActivity.kt

| Filename | Where it is used |
|---|---|
| `home.svg` | Bottom navigation: Home |
| `scan.svg` | Bottom navigation: Scanner |
| `guide.svg` | Bottom navigation: Eco Guide |
| `profile.svg` | Bottom navigation: Profile |
| `recycle.svg` | ReSort logo mark |
| `camera.svg` | Camera shutter button |
| `gallery.svg` | Gallery button |
| `map-pin.svg` | Google Maps recycling-station card |
| `plastic.svg` | Plastic category |
| `paper.svg` | Paper category |
| `cardboard.svg` | Cardboard category |
| `glass.svg` | Glass category |
| `metal.svg` | Metal category |
| `trash.svg` | General waste category |

## SVG recommendations

- Use a square `viewBox`, preferably `0 0 24 24`.
- Prefer simple paths and shapes.
- Use a transparent background.
- Use a single-color stroke/fill. The app applies a tint to the loaded SVG.
- Avoid embedded raster images, external fonts and external references.
- Keep the filenames above unless you also change the corresponding names in `MainActivity.kt`.

Example:

```svg
<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24">
  <path d="M12 3v18M3 12h18" fill="none" stroke="#ffffff" stroke-width="2" stroke-linecap="round"/>
</svg>
```
