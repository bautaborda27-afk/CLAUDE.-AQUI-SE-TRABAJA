// node render.js <htmlDir> <outDir> slug [slug ...]
const { chromium } = require('playwright');
const path = require('path');

(async () => {
  const [htmlDir, outDir, ...slugs] = process.argv.slice(2);
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 1080, height: 1350 }, deviceScaleFactor: 2 });
  for (const slug of slugs) {
    await page.goto('file://' + path.resolve(htmlDir, slug + '.html'));
    await page.evaluate(() => document.fonts.ready);
    await page.waitForTimeout(150);
    await page.screenshot({ path: path.resolve(outDir, slug + '.png') });
    console.log('rendered', slug);
  }
  await browser.close();
})();
