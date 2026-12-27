"""Browser regression: run against the Vite dev server with Python Playwright."""
import argparse
import calendar
from datetime import datetime, timezone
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
          start: url.searchParams.get('start_date'),
          end: url.searchParams.get('end_date'),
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
    const time = [], values = [];
    for (let d = new Date(req.start); d <= new Date(req.end); d.setUTCDate(d.getUTCDate()+1)) {
      time.push(d.toISOString().slice(0,10));
      const month = d.getUTCMonth(), day = d.getUTCDate();
      values.push(cloud === 'missing' ? null : cloud === 'mixed' ?
        (month === 11 ? null : month === 1 ? (day === 1 ? 0 : null) :
         month === 2 ? 0 : month === 0 ? 20 : 60) : cloud);
    }
    req.resolve(new Response(JSON.stringify({
      daily: {time, cloud_cover_mean: values}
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
        "title", "1月 平均云量 20%（31/31天）"
    )
    # Old Shanghai request now succeeds with different data or fails.
    page.evaluate("cloud => finishArchive(0, cloud)", stale_cloud)
    # Drain the response JSON and React render across animation frames.
    page.evaluate("new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)))")
    expect(page.locator(".climate h3")).to_have_text("北京 · 全年观星气候")
    expect(page.locator(".climate-chart > div").first).to_have_attribute(
        "title", "1月 平均云量 20%（31/31天）", timeout=1500
    )


def verify_coverage(page, url, year, mode):
    page.clock.set_fixed_time(datetime(year + 1, 1, 1, 12, tzinfo=timezone.utc))
    page.add_init_script(MOCK)
    page.goto(url)
    page.get_by_role("button", name="观星气候").click()
    page.wait_for_function("archiveRequests.length === 1")
    assert page.evaluate("archiveRequests[0].start") == f"{year}-01-01"
    assert page.evaluate("archiveRequests[0].end") == f"{year}-12-31"
    page.evaluate("mode => finishArchive(0, mode)", mode)
    chart = page.locator(".climate-chart > div")
    expect(chart).to_have_count(12)
    expect(page.locator(".climate > p").first).to_contain_text(f"{year}年1月1日–12月31日")
    expect(chart.nth(11)).to_have_attribute("title", "12月 暂无数据（0/31天）")
    expect(chart.nth(11).locator("span")).to_have_text("—")
    expect(chart.nth(11).locator("i")).to_have_count(0)
    summary = page.locator(".climate-summary")
    if mode == "missing":
        expect(page.locator(".climate-coverage")).to_contain_text("暂无数据：1月")
        expect(page.locator(".climate-chart i")).to_have_count(0)
        expect(summary).to_contain_text("完整月份不足，暂无推荐")
    else:
        feb_days = calendar.monthrange(year, 2)[1]
        expect(chart.nth(1)).to_have_attribute("title", f"2月 平均云量 0%（1/{feb_days}天）")
        expect(chart.nth(1).locator("i.partial")).to_have_count(1)
        expect(page.locator(".climate-coverage")).to_contain_text(f"部分覆盖：2月（1/{feb_days}天）")
        expect(page.locator(".climate-coverage")).to_contain_text("暂无数据：12月")
        expect(chart.nth(2).locator("span")).to_have_text("100%")
        expect(chart.nth(2)).to_have_attribute("title", "3月 平均云量 0%（31/31天）")
        expect(summary).to_contain_text("推荐季节：3月、1月、4月")
        assert "2月" not in summary.inner_text() and "12月" not in summary.inner_text()
    assert page.locator(".climate").evaluate("el => el.scrollWidth <= el.clientWidth + 1")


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
        for year, mode in ((2026, "mixed"), (2024, "mixed"), (2026, "missing")):
            page = browser.new_page(viewport={"width": 390, "height": 844})
            try:
                verify_coverage(page, args.url, year, mode)
                print(f"PASS: {year} {mode} coverage, rankings and chart")
            finally:
                page.close()
        browser.close()
