# Web browser regression tests

The climate request race test uses a real Chromium browser with deterministic
weather responses. It checks that a delayed response or error from the previous
city cannot replace the current city's climate chart. It also checks the previous-year
request, complete and partial months (including leap February), truly clear months,
and all-missing responses on a mobile viewport. Missing or partial months must
not appear in recommendations.

From the repository root, install Python Playwright (and its browser, if needed),
then start the development server:

```sh
npm ci
python -m pip install playwright
python -m playwright install chromium
npm run dev -- --host 127.0.0.1 --port 4173
```

In another terminal:

```sh
python tests/climate-race.py
```

An installed Chromium executable can also be supplied with
`--chromium-path /path/to/chromium`, or the development URL with `--url`.
