"""Browser regression: run against the Vite dev server with Python Playwright."""
import argparse
import os
from playwright.sync_api import sync_playwright, expect

MOCK = """
(() => {
  const original = window.fetch.bind(window);
  window.archiveRequests = [];
  window.fetch = (input, options) => {
    const url = new URL(typeof input === 'string' ? input : input.url, location.href);
    if (url.hostname === 'archive-api.open-meteo.com') {
      // Deliberately resolve even canceled requests: a body/result can already
      // be queued when the user switches cities or closes the tab.
      return new Promise((resolve, reject) => {
        window.archiveRequests.push({
          lat: Number(url.searchParams.get('latitude')),
          resolve, reject
        });
      });
    }
    if (url.hostname.endsWith('open-meteo.com')) {
      // Forecast is unrelated; its existing demo fallback is sufficient.
      return Promise.reject(new Error('mock forecast offline'));
    }
    return original(input, options);
  };
  window.finishArchive = (index, cloud) => {
    const req = window.archiveRequests[index];
    if (cloud === null) return req.reject(new Error('mock archive failure'));
    const time = Array.from({length: 12}, (_, i) =>
      '2025-' + String(i + 1).padStart(2, '0') + '-01');
    req.resolve(new Response(JSON.stringify({
      daily: {time, cloud_cover_mean: Array(12).fill(cloud)}
    }), {headers: {'Content-Type': 'application/json'}}));
  };
})();
"""


def verify(page, url, stale_cloud):
    page.add_init_script(MOCK)
    page.goto(url)
    page.get_by_role("button", name="观星气候").click()
    page.wait_for_function("archiveRequests.length === 1")
    assert page.evaluate("archiveRequests[0].lat") == 31.2304
    page.locator(".topline button").click()
    page.locator(".quick-cities").get_by_role("button", name="北京").click()
    page.wait_for_function("archiveRequests.length === 2")
    assert page.evaluate("archiveRequests[1].lat") == 39.9042
    expect(page.locator(".climate h3")).to_have_text("北京 · 全年观星气候")
    page.evaluate("finishArchive(1, 20)")
    expect(page.locator(".climate-chart > div").first).to_have_attribute(
        "title", "1月 平均云量 20%"
    )
    # Old Shanghai request now succeeds with different data or fails.
    page.evaluate("cloud => finishArchive(0, cloud)", stale_cloud)
    # Drain the response JSON and React render across animation frames.
    page.evaluate("new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)))")
    expect(page.locator(".climate h3")).to_have_text("北京 · 全年观星气候")
    expect(page.locator(".climate-chart > div").first).to_have_attribute(
        "title", "1月 平均云量 20%", timeout=1500
    )


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--url", default="http://127.0.0.1:4173/")
    parser.add_argument("--chromium-path", default=os.environ.get("CHROMIUM_PATH"))
    args = parser.parse_args()
    with sync_playwright() as playwright:
        browser = playwright.chromium.launch(
            executable_path=args.chromium_path, headless=True,
            args=["--no-sandbox"],
        )
        for stale_cloud in (90, None):
            page = browser.new_page()
            try:
                verify(page, args.url, stale_cloud)
                print(f"PASS: outdated Shanghai {'failure' if stale_cloud is None else 'success'} ignored")
            finally:
                page.close()
        browser.close()
