// Full-screen animated gradient + particles (rain, snow, sleet, clouds, fog, stars, sun glow, lightning).
// Particles are pure functions of time, so nothing is allocated per frame.

const rand = (seed) => () => ((seed = (seed * 16807) % 2147483647) - 1) / 2147483646;
const makeParticles = (n, seed) => {
  const r = rand(seed);
  return Array.from({ length: n }, () => ({ x: r(), phase: r(), speed: 0.6 + r() * 0.8, size: r(), alpha: 0.35 + r() * 0.65, wobble: r() * Math.PI * 2 }));
};
const DROPS = makeParticles(130, 11), FLAKES = makeParticles(100, 23), STARS = makeParticles(70, 37), CLOUDS = makeParticles(6, 51);

export class WeatherBackground {
  constructor(canvas) {
    this.canvas = canvas;
    this.ctx = canvas.getContext('2d');
    this.from = null;
    this.to = null;
    this.blendStart = 0;
    this.start = performance.now();
    this.running = false;
    this.reduced = matchMedia('(prefers-reduced-motion: reduce)').matches;
    this.resize = this.resize.bind(this);
    addEventListener('resize', this.resize);
    this.resize();
    document.addEventListener('visibilitychange', () => (document.hidden ? this.stop() : this.play()));
  }

  resize() {
    const dpr = Math.min(devicePixelRatio || 1, 2);
    this.w = innerWidth; this.h = innerHeight;
    this.canvas.width = this.w * dpr; this.canvas.height = this.h * dpr;
    this.ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    if (!this.running) this.draw(performance.now());
  }

  set(visuals) {
    if (this.to && this.to.gradient.join() === visuals.gradient.join() && this.to.particles === visuals.particles) return;
    this.from = this.to ?? visuals;
    this.to = visuals;
    this.blendStart = performance.now();
    document.querySelector('meta[name=theme-color]')?.setAttribute('content', visuals.gradient[0]);
    document.body.classList.toggle('pale', !!visuals.pale);
    this.play();
  }

  play() {
    if (this.running || document.hidden) return;
    this.running = true;
    const loop = (now) => {
      if (!this.running) return;
      this.draw(now);
      if (this.reduced && now - this.blendStart > 1000) { this.running = false; return; }
      requestAnimationFrame(loop);
    };
    requestAnimationFrame(loop);
  }

  stop() { this.running = false; }

  draw(now) {
    if (!this.to) return;
    const { ctx, w, h } = this;
    const t = this.reduced ? 0 : (now - this.start) / 1000;
    const k = Math.min(1, (now - this.blendStart) / 900);
    const mix = (a, b) => {
      const pa = parseInt(a.slice(1), 16), pb = parseInt(b.slice(1), 16);
      const ch = (s) => Math.round(((pa >> s) & 255) * (1 - k) + ((pb >> s) & 255) * k);
      return `rgb(${ch(16)},${ch(8)},${ch(0)})`;
    };
    const g = ctx.createLinearGradient(0, 0, 0, h);
    this.to.gradient.forEach((c, i) => g.addColorStop(i / 2, mix(this.from.gradient[i], c)));
    ctx.globalAlpha = 1;
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, w, h);

    // Slowly wandering soft light: the "living" gradient.
    const cx = w * (0.5 + 0.35 * Math.sin((t * 2 * Math.PI) / 40));
    const cy = h * (0.18 + 0.06 * Math.cos((t * 2 * Math.PI) / 55));
    this.glow(cx, cy, Math.max(w, 400) * 0.9, [[0, 'rgba(255,255,255,0.10)'], [1, 'rgba(255,255,255,0)']]);

    ctx.globalAlpha = k;
    this.particles(this.to.particles, Math.max(0.15, Math.min(1, this.to.intensity)), t);
    if (k < 1) { ctx.globalAlpha = 1 - k; this.particles(this.from.particles, this.from.intensity, t); }
    ctx.globalAlpha = 1;
  }

  glow(x, y, r, stops) {
    const g = this.ctx.createRadialGradient(x, y, 0, x, y, r);
    stops.forEach(([o, c]) => g.addColorStop(o, c));
    this.ctx.fillStyle = g;
    this.ctx.fillRect(x - r, y - r, r * 2, r * 2);
  }

  particles(kind, k, t) {
    switch (kind) {
      case 'sun': return this.sun(t);
      case 'stars': return this.stars(t);
      case 'clouds': return this.clouds(t, 0.07 + 0.08 * k);
      case 'fog': return this.fog(t, 0.10 + 0.08 * k);
      case 'drizzle': this.clouds(t, 0.06); return this.rain(DROPS.slice(0, 40 + 90 * k), t, 0.55, 10, 1.2, 0.35);
      case 'rain': this.clouds(t, 0.06); return this.rain(DROPS.slice(0, 40 + 90 * k), t, 0.9 + 0.4 * k, 16 + 10 * k, 1.5, 0.45);
      case 'sleet': this.rain(DROPS.slice(0, 60), t, 0.8, 14, 1.4, 0.4); return this.snow(FLAKES.slice(0, 50), t);
      case 'snow': this.clouds(t, 0.05); return this.snow(FLAKES.slice(0, 30 + 70 * k), t);
      case 'thunder': this.clouds(t, 0.09); this.rain(DROPS, t, 1.2, 22, 1.5, 0.45); return this.lightning(t);
    }
  }

  sun(t) {
    const pulse = 1 + 0.05 * Math.sin((t * 2 * Math.PI) / 6);
    this.glow(this.w * 0.88, this.h * 0.04, Math.max(this.w, 400) * 0.85 * pulse,
      [[0, 'rgba(255,243,207,0.5)'], [0.18, 'rgba(255,227,160,0.3)'], [0.5, 'rgba(255,210,122,0.1)'], [1, 'rgba(255,210,122,0)']]);
  }

  stars(t) {
    const { ctx } = this;
    for (const s of STARS) {
      const tw = 0.55 + 0.45 * Math.sin(t * (0.8 + s.speed) + s.wobble);
      ctx.fillStyle = `rgba(255,255,255,${(s.alpha * tw * 0.85).toFixed(3)})`;
      ctx.beginPath();
      ctx.arc(s.x * this.w, s.phase * this.h * 0.55, 0.6 + s.size * 1.4, 0, Math.PI * 2);
      ctx.fill();
    }
  }

  clouds(t, alpha) {
    const { ctx, w, h } = this;
    CLOUDS.forEach((c, i) => {
      const x = (((c.x + t * 0.006 * c.speed) % 1.4) - 0.2) * w;
      const y = h * (0.06 + 0.42 * c.phase);
      const r = Math.max(w, 400) * (0.35 + 0.25 * c.size);
      ctx.save();
      ctx.translate(x, y);
      ctx.scale(1.4, 0.6);
      const a = alpha * (i % 2 ? 0.7 : 1);
      const g = ctx.createRadialGradient(0, 0, 0, 0, 0, r);
      g.addColorStop(0, `rgba(255,255,255,${a})`); g.addColorStop(1, 'rgba(255,255,255,0)');
      ctx.fillStyle = g;
      ctx.fillRect(-r, -r, r * 2, r * 2);
      ctx.restore();
    });
  }

  fog(t, alpha) {
    const { ctx, w, h } = this;
    CLOUDS.forEach((b, i) => {
      const shift = Math.sin(t * 0.05 * b.speed + b.wobble) * w * 0.25;
      const y = h * (0.15 + i * 0.15), bh = h * 0.1;
      const g = ctx.createLinearGradient(0, y - bh, 0, y + bh);
      g.addColorStop(0, 'rgba(255,255,255,0)'); g.addColorStop(0.5, `rgba(255,255,255,${alpha})`); g.addColorStop(1, 'rgba(255,255,255,0)');
      ctx.fillStyle = g;
      ctx.fillRect(-w * 0.4 + shift, y - bh, w * 1.8, bh * 2);
    });
  }

  rain(drops, t, speed, len, width, alpha) {
    const { ctx, w, h } = this;
    const slant = 0.18, travel = h + len * 2;
    ctx.lineWidth = width;
    ctx.lineCap = 'round';
    for (const d of drops) {
      const p = (d.phase + t * speed * d.speed * 0.9) % 1;
      const y = p * travel - len;
      const x = (d.x * (w + 200) - 100 + y * slant) % (w + 100);
      ctx.strokeStyle = `rgba(255,255,255,${(alpha * d.alpha).toFixed(3)})`;
      ctx.beginPath(); ctx.moveTo(x, y); ctx.lineTo(x - len * slant, y - len); ctx.stroke();
    }
  }

  snow(flakes, t) {
    const { ctx, w, h } = this;
    for (const f of flakes) {
      const p = (f.phase + t * 0.045 * f.speed) % 1;
      const y = p * (h + 40) - 20;
      const x = f.x * w + Math.sin(t * 0.8 * f.speed + f.wobble) * 18;
      ctx.fillStyle = `rgba(255,255,255,${(0.55 + 0.32 * f.alpha).toFixed(3)})`;
      ctx.beginPath(); ctx.arc(x, y, 1.5 + f.size * 2.6, 0, Math.PI * 2); ctx.fill();
    }
  }

  lightning(t) {
    const c = t % 7.3;
    const f = c < 0.08 ? c / 0.08 : c < 0.16 ? 1 - (c - 0.08) / 0.08 : c >= 0.24 && c <= 0.34 ? 0.6 : 0;
    if (f > 0) { this.ctx.fillStyle = `rgba(255,255,255,${0.22 * f})`; this.ctx.fillRect(0, 0, this.w, this.h); }
  }
}
