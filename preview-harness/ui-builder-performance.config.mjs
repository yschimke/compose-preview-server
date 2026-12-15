import { defineConfig } from "@playwright/test";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));

export default defineConfig({
    testDir: ".",
    testMatch: /ui-builder-performance\.spec\.mjs/,
    outputDir: resolve(here, "test-results/ui-builder-performance"),
    // Room for the server's own 60 s readiness wait (ui-builder-performance.spec.mjs) to report,
    // with its log, before the test itself times out.
    timeout: process.env.UI_BUILDER_PERF === "1" ? 180_000 : 120_000,
    fullyParallel: false,
    reporter: process.env.CI ? "github" : "list",
    use: {
        // Harness lanes stay isolated: a service worker registered by one page (the UI builder
        // ships one) must never answer another lane's requests from its cache.
        serviceWorkers: "block",
        browserName: "chromium",
        viewport: { width: 1440, height: 900 },
        trace: "retain-on-failure",
        launchOptions: {
            args: ["--enable-unsafe-swiftshader", "--use-gl=angle"],
            ...(process.env.HARNESS_CHROMIUM
                ? { executablePath: process.env.HARNESS_CHROMIUM }
                : {}),
        },
    },
});
