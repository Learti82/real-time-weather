# Weather icon license

All weather icons, UI glyphs, the launcher icon and the notification icon in this repository are
**original artwork made for this project**. They are plain geometry (circles, arcs and lines)
written as Android vector drawables by [`tools/generate_icons.py`](tools/generate_icons.py), which
is the single source of truth: edit the script and re-run it to change an icon.

- Files: `app/src/main/res/drawable/ic_wx_*.xml`, `ic_*.xml`, `ic_launcher_*.xml`, `ic_stat_weather.xml`
- License: **MIT**, the same license as the rest of the project (see [`LICENSE`](LICENSE)).
- No third-party icon sets, fonts, images or OEM (OPPO / ColorOS / Xiaomi) assets are included.

## Data attribution

Weather, air-quality, pollen and geocoding data come from [Open-Meteo.com](https://open-meteo.com/),
licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The app shows this
attribution on the main screen and in Settings → About.
