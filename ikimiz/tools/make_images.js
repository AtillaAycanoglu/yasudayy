// Uygulama simgesini ve widget seçicideki önizleme resimlerini çizer.
// usage: node make_images.js <out_dir>
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');

(async () => {
  const out = process.argv[2];
  fs.mkdirSync(out, { recursive: true });
  const b = await chromium.launch();
  const p = await b.newPage();
  await p.setContent('<html><body></body></html>');
  const imgs = await p.evaluate(() => {
    const BG1 = '#2a0e2e', BG2 = '#6b1d48', ACCENT = '#ff9ebb', LABEL = 'rgba(255,194,214,.85)', MUTED = 'rgba(255,255,255,.7)';
    const F = 'Roboto, "Noto Sans", "DejaVu Sans", Arial, sans-serif';
    function canvas(w, h) { const c = document.createElement('canvas'); c.width = w; c.height = h; return [c, c.getContext('2d')]; }
    function rr(g, x, y, w, h, r) { g.beginPath(); g.moveTo(x + r, y); g.arcTo(x + w, y, x + w, y + h, r); g.arcTo(x + w, y + h, x, y + h, r); g.arcTo(x, y + h, x, y, r); g.arcTo(x, y, x + w, y, r); g.closePath(); }
    function bg(g, w, h, r) {
      const lg = g.createLinearGradient(0, 0, w, h); lg.addColorStop(0, BG1); lg.addColorStop(1, BG2);
      rr(g, 0, 0, w, h, r); g.fillStyle = lg; g.fill();
      const rg = g.createRadialGradient(w * .95, h * .05, 0, w * .95, h * .05, Math.max(w, h) * .75);
      rg.addColorStop(0, 'rgba(255,111,159,.33)'); rg.addColorStop(1, 'rgba(255,111,159,0)');
      g.fillStyle = rg; g.fill();
    }
    function heart(g, cx, cy, s, fill) {
      g.beginPath(); g.moveTo(cx, cy + s * .35);
      g.bezierCurveTo(cx - s * 1.0, cy - s * .25, cx - s * .45, cy - s * .95, cx, cy - s * .45);
      g.bezierCurveTo(cx + s * .45, cy - s * .95, cx + s * 1.0, cy - s * .25, cx, cy + s * .35);
      g.closePath(); g.fillStyle = fill; g.fill();
    }
    function text(g, t, x, y, size, color, weight, align, maxW, spacing) {
      g.font = `${weight} ${size}px ${F}`; g.fillStyle = color; g.textAlign = align || 'left';
      if (spacing) g.letterSpacing = spacing + 'px'; else g.letterSpacing = '0px';
      if (maxW) { const w = g.measureText(t).width; if (w > maxW) { g.font = `${weight} ${size * maxW / w}px ${F}`; } }
      g.fillText(t, x, y);
    }
    function big(g, num, unit, cx, y, size) {
      g.letterSpacing = '0px';
      g.font = `700 ${size}px ${F}`; const nw = g.measureText(num).width;
      g.font = `500 ${size * .34}px ${F}`; const uw = g.measureText(' ' + unit).width;
      const x = cx - (nw + uw) / 2;
      text(g, num, x, y, size, '#fff', 700, 'left'); text(g, ' ' + unit, x + nw, y, size * .34, ACCENT, 500, 'left');
    }
    function days(g, x, y, w, h) {
      const base = Math.min(h, w * 1.1), cx = x + w / 2;
      text(g, 'BİRLİKTE', cx, y + base * .15, base * .095, LABEL, 500, 'center', w * .9, base * .013);
      big(g, '487', 'gün', cx, y + h * .64, base * .4);
      text(g, '500. güne 13 gün', cx, y + h * .94, base * .085, MUTED, 400, 'center', w * .95);
    }
    function dist(g, x, y, w, h) {
      const base = Math.min(h, w * 1.1), cx = x + w / 2;
      text(g, 'ARAMIZDA', cx, y + base * .15, base * .095, LABEL, 500, 'center', w * .9, base * .013);
      big(g, '342', 'km', cx, y + h * .64, base * .4);
      text(g, 'Sevgilim · 5 dk önce', cx, y + h * .94, base * .085, MUTED, 400, 'center', w * .95);
    }
    function question(g, x, y, w, h, lines) {
      const ls = Math.min(h * (lines > 2 ? .095 : .15), w * .045);
      text(g, 'GÜNÜN SORUSU', x, y + ls, ls, LABEL, 500, 'left', w, ls * .14);
      const qs = Math.min((h - ls * 3.3) / (lines > 2 ? 2.6 : 1.6), w * .075);
      const qa = lines > 2 ? ['Bir sonraki buluşmamızda', 'ne yapalım?'] : ['Bir sonraki buluşmamızda ne yapalım?'];
      const top = y + ls * 1.7, avail = (y + h - ls * 1.7) - top, th = qa.length * qs * 1.22;
      qa.forEach((l, i) => text(g, l, x, top + (avail - th) / 2 + qs * (i + .95) * 1.18, qs, '#fff', 500, 'left', w));
      text(g, '✓ Cevapladın    ⏳ Sevgilim bekleniyor', x, y + h - ls * .26, ls * 1.05, MUTED, 400, 'left', w);
    }
    function tile(g, x, y, w, h, r) { rr(g, x, y, w, h, r); g.fillStyle = 'rgba(255,255,255,.10)'; g.fill(); }

    const res = {};
    { // icon
      const [c, g] = canvas(192, 192);
      bg(g, 192, 192, 44);
      heart(g, 78, 104, 62, 'rgba(255,158,187,.95)');
      heart(g, 116, 96, 62, 'rgba(255,255,255,.92)');
      res.icon = c.toDataURL();
    }
    { const [c, g] = canvas(320, 320); bg(g, 320, 320, 38); days(g, 22, 22, 276, 276); res.prev_days = c.toDataURL(); }
    { const [c, g] = canvas(320, 320); bg(g, 320, 320, 38); dist(g, 22, 22, 276, 276); res.prev_distance = c.toDataURL(); }
    { const [c, g] = canvas(640, 340); bg(g, 640, 340, 40); question(g, 24, 24, 592, 292, 4); res.prev_question = c.toDataURL(); }
    {
      const W = 640, H = 340, [c, g] = canvas(W, H); bg(g, W, H, 40);
      const pad = 24, gap = 14, iw = W - 2 * pad, ih = H - 2 * pad, topH = (ih - gap) * .54, tw = (iw - gap) / 2;
      tile(g, pad, pad, tw, topH, 26); tile(g, pad + tw + gap, pad, tw, topH, 26);
      const ins = Math.min(tw, topH) * .06;
      days(g, pad + ins, pad + ins, tw - 2 * ins, topH - 2 * ins);
      dist(g, pad + tw + gap + ins, pad + ins, tw - 2 * ins, topH - 2 * ins);
      const qy = pad + topH + gap, qh = ih - topH - gap;
      question(g, pad + qh * .04, qy + qh * .04, iw - qh * .08, qh * .92, 2);
      res.prev_all = c.toDataURL();
    }
    return res;
  });
  for (const [k, v] of Object.entries(imgs)) fs.writeFileSync(path.join(out, k + '.png'), Buffer.from(v.split(',')[1], 'base64'));
  await b.close();
  console.log('images ->', out);
})();
