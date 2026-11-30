// Renders the Realm Rush launcher icon (192x192): a few pixel-art realms on an island. usage: node make_realm_icon.js <out.png>
const { chromium } = require('playwright');
(async () => {
  const b = await chromium.launch(); const p = await b.newPage();
  const data = await p.evaluate(() => {
    const S = 24, c = document.createElement('canvas'); c.width = c.height = 192; const g = c.getContext('2d');
    const r = 42; g.beginPath(); g.moveTo(r, 0); g.arcTo(192, 0, 192, 192, r); g.arcTo(192, 192, 0, 192, r); g.arcTo(0, 192, 0, 0, r); g.arcTo(0, 0, 192, 0, r); g.closePath(); g.clip();
    g.fillStyle = '#0e2654'; g.fillRect(0, 0, 192, 192);
    const cols = { a: '#ffcc3d', b: '#3dd6ff', c: '#ff5a7a', d: '#6fcf5a' }, dark = { a: '#8c6d12', b: '#16778f', c: '#8f2a3d', d: '#3a7a2c' };
    const own = (x, y) => { const dx = x - 11.5, dy = y - 11.5; if (dx * dx + dy * dy > 92 + Math.sin(x * 1.7) * 9 + Math.cos(y * 1.3) * 9) return null;
      return x < 12 && y < 12 ? 'a' : x >= 12 && y < 13 ? 'b' : x < 11 ? 'c' : 'd'; };
    for (let y = 0; y < S; y++) for (let x = 0; x < S; x++) {
      const o = own(x, y); if (!o) continue;
      const edge = [[1,0],[-1,0],[0,1],[0,-1]].some(([dx, dy]) => own(x + dx, y + dy) !== o);
      g.fillStyle = edge ? dark[o] : cols[o]; g.fillRect(x * 8, y * 8, 8, 8);
    }
    g.font = '900 44px system-ui'; g.textAlign = 'center'; g.textBaseline = 'middle'; g.lineWidth = 7; g.strokeStyle = 'rgba(0,0,0,.6)'; g.fillStyle = '#fff';
    g.strokeText('RR', 96, 98); g.fillText('RR', 96, 98);
    return c.toDataURL('image/png').split(',')[1];
  });
  require('fs').writeFileSync(process.argv[2], Buffer.from(data, 'base64')); await b.close();
})();
