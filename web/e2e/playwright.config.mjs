import { defineConfig, devices } from "@playwright/test";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";

// Story S2-23: the MP3 calibration runs on Chromium; on Firefox when a Firefox is
// available (bundled Playwright build or FIREFOX_PATH); Safari cannot run on Windows
// runners, so the sprint review records that instead.
function bundled(name) {
  const dir = path.join(os.homedir(), "AppData", "Local", "ms-playwright");
  if (!fs.existsSync(dir)) {
    return null;
  }
  for (const entry of fs.readdirSync(dir)) {
    if (entry.startsWith(name + "-")) {
      return entry;
    }
  }
  return null;
}

const projects = [
  {
    name: "chromium",
    use: {
      ...devices["Desktop Chrome"],
      ...(process.env.CHROME_PATH
        ? { launchOptions: { executablePath: process.env.CHROME_PATH } }
        : { channel: "chrome" }),
    },
  },
];
const firefoxPath = process.env.FIREFOX_PATH || null;
if (firefoxPath || bundled("firefox")) {
  projects.push({
    name: "firefox",
    use: {
      ...devices["Desktop Firefox"],
      ...(firefoxPath ? { launchOptions: { executablePath: firefoxPath } } : {}),
    },
  });
} else {
  console.log("firefox project skipped: no bundled Playwright Firefox and no FIREFOX_PATH");
}

export default defineConfig({
  testDir: ".",
  testMatch: "*.spec.mjs",
  timeout: 120_000,
  reporter: [["list"]],
  use: { baseURL: `http://127.0.0.1:${process.env.CW_AUDIO_PORT || 8901}` },
  webServer: {
    command: "node server.mjs",
    port: Number(process.env.CW_AUDIO_PORT || 8901),
    reuseExistingServer: true,
  },
  projects,
});
