"""Browser regression for the selected-night local/AI report."""
import argparse
from datetime import datetime, timezone
from playwright.sync_api import sync_playwright, expect

MOCK = """
(() => {
  const original = window.fetch.bind(window);
  window.aiRequests = [];
  window.fetch = async (input, options) => {
    const url = new URL(typeof input === 'string' ? input : input.url, location.href);
    if (url.hostname === 'mock-ai.invalid') {
      const body = JSON.parse(options.body);
      window.aiRequests.push(body);
      return new Response(JSON.stringify({choices:[{message:{content:body.messages[1].content}}]}));
    }
    if (url.hostname === 'air-quality-api.open-meteo.com') {
      return new Response(JSON.stringify({hourly:{time:[],us_aqi:[],pm2_5:[]}}));
    }
    if (url.hostname === 'api.open-meteo.com') {
      const ec = url.searchParams.get('models') === 'ecmwf_ifs025';
      const rows = [
        ['2026-12-29T12:00', 15, 10, 40],
        ['2026-12-29T18:00', 8, 1, ec ? 0 : 100],
        ['2026-12-30T18:00', -5, -6, 0],
        ['2026-12-30T19:00', -6, -7, 0],
        ['2026-12-31T18:00', -10, -15, 0]
      ].filter(([time]) => {
        if (window.reportMode === 'disjoint' && time.startsWith('2026-12-30T'))
          return ec ? time.endsWith('18:00') : time.endsWith('19:00');
        if (window.reportMode === 'missing' && time.startsWith('2026-12-30T')) return ec;
        if (window.reportMode === 'empty' && time.startsWith('2026-12-30T')) return false;
        return true;
      });
      return new Response(JSON.stringify({hourly:{
        time:rows.map(r=>r[0]),temperature_2m:rows.map(r=>r[1]),
        dew_point_2m:rows.map(r=>r[2]),cloud_cover:rows.map(r=>r[3]),
        relative_humidity_2m:rows.map(()=>50),wind_speed_10m:rows.map(()=>1)
      }}));
    }
    return original(input, options);
  };
})();
"""

def verify(browser, url, mode, custom=False):
    page = browser.new_page(timezone_id="Asia/Shanghai", viewport={"width": 430, "height": 932})
    page.clock.set_fixed_time(datetime(2026, 12, 29, 4, tzinfo=timezone.utc))
    page.add_init_script(f"window.reportMode={mode!r};" + (
        "localStorage.setItem('sky-api-key','fixture-key');"
        "localStorage.setItem('sky-api-url','https://mock-ai.invalid/chat');" if custom else ""
    ))
    page.add_init_script(MOCK)
    page.goto(url)
    expect(page.locator(".matrix-cell").first).not_to_contain_text("暂无")
    page.get_by_role("button", name="明日夜晚").click()
    page.get_by_role("button", name="AI最佳观星时机").click()
    report = page.locator(".ai-report")
    expect(report).to_contain_text("明晚观星决策", timeout=10000)
    expect(report).to_contain_text("本报告为本地规则估算", timeout=15000)
    if mode == "empty":
        expect(report).to_contain_text("EC 主模型评分 暂无数据")
        expect(report).to_contain_text("所选模型该夜暂无气象数据")
    else:
        expect(report).to_contain_text("温度 -5.0℃")
    if mode == "complete":
        expect(report).to_contain_text("两模型评分较为接近")
        expect(report).to_contain_text("2 个重叠小时")
    else:
        expect(report).to_contain_text("无法比较")
        expect(report).not_to_contain_text("两模型评分较为接近")
    if mode == "missing":
        expect(report).to_contain_text("ICON 参考模型评分 暂无数据")
    if custom:
        assert len(page.evaluate("aiRequests")) == 1
        body = page.evaluate("aiRequests[0].messages[1].content")
        assert "明晚观星决策" in body and "温度 -5.0℃" in body
    page.close()
    print(f"PASS {mode}, custom={custom}")

if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--url", default="http://127.0.0.1:4173")
    p.add_argument("--chromium-path", default=None)
    args = p.parse_args()
    with sync_playwright() as pw:
        browser = pw.chromium.launch(executable_path=args.chromium_path, args=["--no-sandbox"])
        for mode in ("complete", "disjoint", "missing", "empty"):
            verify(browser, args.url, mode)
        verify(browser, args.url, "complete", custom=True)
        browser.close()
