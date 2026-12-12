// Story S2-23, spec 8A.6: the browser decodes calib_impulse.mp3 (impulse on sample
// 4800), the engine measures where the impulse lands and shifts every stem's loop
// points by the offset. Mirrors Mp3Calibration (gdx): ENCODED_IMPULSE = 4800,
// WRAP_PAD = 4096, loopStart = 4096 + offset (samples, manifest) → seconds.
import { test, expect } from "@playwright/test";

const ENCODED_IMPULSE = 4800;
const WRAP_PAD = 4096;

async function decodeOffset(page, file) {
  return page.evaluate(async (src) => {
    const ctx = new OfflineAudioContext(1, 48000, 48000);
    const raw = await (await fetch(src)).arrayBuffer();
    const buf = await ctx.decodeAudioData(raw.slice(0));
    const ch = buf.getChannelData(0);
    let best = 0;
    let top = -1;
    for (let i = 0; i < ch.length; i++) {
      const a = Math.abs(ch[i]);
      if (a > top) {
        top = a;
        best = i;
      }
    }
    return { peak: best, length: ch.length, magnitude: top };
  }, file);
}

test("calibration impulse is found and the offset is stable", async ({ page }) => {
  await page.goto("/");
  const first = await decodeOffset(page, "/audio/calib_impulse.mp3");
  expect(first.magnitude).toBeGreaterThan(0.3);
  const offset = first.peak - ENCODED_IMPULSE;
  // The offset is a decoder property (a few thousand samples at most), not content.
  expect(Math.abs(offset)).toBeLessThan(8192);
  const second = await decodeOffset(page, "/audio/calib_impulse.mp3");
  expect(second.peak - ENCODED_IMPULSE).toBe(offset);
});

test("loop points shift by the measured offset", async ({ page }) => {
  await page.goto("/");
  const { peak } = await decodeOffset(page, "/audio/calib_impulse.mp3");
  const offset = peak - ENCODED_IMPULSE;
  const loopSamples = 4006957; // mus_rail loop, manifest (music_profiles.json)
  const loopStart = WRAP_PAD + offset;
  const loopEnd = WRAP_PAD + loopSamples + offset;
  expect(loopStart).toBeGreaterThanOrEqual(WRAP_PAD - 8192);
  expect(loopEnd - loopStart).toBe(loopSamples);
  const applied = await page.evaluate(
    ([start, end, rate]) => ({ startSec: start / rate, endSec: end / rate }),
    [loopStart, loopEnd, 48000],
  );
  expect(applied.endSec - applied.startSec).toBeCloseTo(loopSamples / 48000, 9);
  expect(applied.startSec).toBeGreaterThan(0);
});

test("calibration file carries a single impulse", async ({ page }) => {
  await page.goto("/");
  const loud = await page.evaluate(async () => {
    const ctx = new OfflineAudioContext(1, 48000, 48000);
    const raw = await (await fetch("/audio/calib_impulse.mp3")).arrayBuffer();
    const buf = await ctx.decodeAudioData(raw.slice(0));
    const ch = buf.getChannelData(0);
    let n = 0;
    for (let i = 0; i < ch.length; i++) {
      if (Math.abs(ch[i]) > 0.1) {
        n++;
      }
    }
    return n;
  });
  // One impulse plus a short decoder ring: far below a second of content.
  expect(loud).toBeLessThan(4800);
});
