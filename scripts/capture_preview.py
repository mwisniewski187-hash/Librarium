#!/usr/bin/env python3
"""Capture the INTERACTIVE WEB MOCK (not Android screenshots) for private CI artifacts."""
from pathlib import Path
from urllib.parse import urljoin
from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parents[1]
PAGE = ROOT / "preview" / "index.html"
OUT = ROOT / "build" / "ui-preview"
OUT.mkdir(parents=True, exist_ok=True)

with sync_playwright() as playwright:
    browser = playwright.chromium.launch(headless=True, args=["--no-sandbox"])
    page = browser.new_page(viewport={"width": 1600, "height": 1040},
                            device_scale_factor=1, reduced_motion="reduce")
    errors = []
    page.on("pageerror", lambda exc: errors.append(str(exc)))
    page.goto(PAGE.as_uri(), wait_until="load")
    page.locator(".cover").first.wait_for()
    page.screenshot(path=str(OUT / "01-biblioteka-tablet.png"), full_page=True)

    # The preview is a static web UI; these are screenshots of an HTML prototype.
    page.locator('[data-book="0"]').first.click()
    page.locator(".reader").wait_for()
    page.screenshot(path=str(OUT / "02-czytnik-13-cali.png"), full_page=True)

    page.locator('[data-drawer="appearance"]').first.click()
    page.locator(".reader-drawer").wait_for()
    page.screenshot(path=str(OUT / "03-panel-typografii.png"), full_page=True)

    page.locator('[data-paper="night"]').first.click()
    page.locator('.reader[data-paper="night"]').wait_for()
    page.screenshot(path=str(OUT / "04-motyw-nocny.png"), full_page=True)

    page.locator('[data-action="closeReader"]').first.click()
    page.locator('[data-tab="settings"]').first.click()
    page.locator(".settings-section").wait_for()
    page.screenshot(path=str(OUT / "05-ustawienia.png"), full_page=True)

    # Phone layout is a separate responsive check.
    page.locator("#toggle-device").click()
    page.screenshot(path=str(OUT / "06-telefon.png"), full_page=True)

    if errors:
        raise RuntimeError("Web preview JavaScript exceptions:\n" + "\n".join(errors))
    browser.close()

print(f"Created 6 web UI preview screenshots in {OUT}")
